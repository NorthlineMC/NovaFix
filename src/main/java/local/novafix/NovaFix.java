package local.novafix;

import java.lang.classfile.*;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.lang.instrument.*;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.logging.Level;
import org.bukkit.plugin.java.JavaPlugin;
import static java.lang.constant.ConstantDescs.*;

public final class NovaFix extends JavaPlugin {
    private static final String OFFICIAL="a85f346940ff29211ab6fbf3df855d5b618fac85589f1d523e1d2c32bbc188a9";
    private static final String SLOT="xyz.xenondevs.nova.ui.menu.item.NoSlotItem";
    private static final String CONFIG="xyz.xenondevs.nova.config.ConfigStorage$ConfigProviderImpl";
    private static final String CLICK="(Lorg/bukkit/event/inventory/ClickType;Lorg/bukkit/entity/Player;Lxyz/xenondevs/invui/Click;)V";
    private static final String READ="(Lkotlinx/serialization/json/JsonElement;Lkotlinx/serialization/json/Json;Lkotlinx/serialization/KSerializer;Lkotlin/jvm/functions/Function1;[Ljava/util/List;)Ljava/lang/Object;";

    private static Object readStatic(Class<?> type,String name) throws ReflectiveOperationException {
        Field f=type.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(null);
    }

    @Override public void onEnable(){
        try {
            var nova=Objects.requireNonNull(getServer().getPluginManager().getPlugin("Nova"));
            var jar=Path.of(nova.getClass().getProtectionDomain().getCodeSource().getLocation().toURI());
            var digest=MessageDigest.getInstance("SHA-256");
            try(var in=Files.newInputStream(jar);var hash=new DigestInputStream(in,digest)){
                hash.transferTo(java.io.OutputStream.nullOutputStream());
            }
            if(!OFFICIAL.equals(HexFormat.of().formatHex(digest.digest())))
                throw new IllegalStateException("Only the official Nova 0.25.0-alpha.11 for 26.3 is supported: "+jar);
            var agent=Class.forName("xyz.xenondevs.origami.OrigamiAgent",false,ClassLoader.getSystemClassLoader());
            var jit=(Class<?>)readStatic(agent,"origamiJit");
            var inst=(Instrumentation)readStatic(jit,"instrumentation");
            if(!inst.isRetransformClassesSupported())throw new IllegalStateException("Retransformation unavailable");
            var loader=nova.getClass().getClassLoader();
            Class<?> slot=Class.forName(SLOT,false,loader), config=Class.forName(CONFIG,false,loader);
            if(!inst.isModifiableClass(slot)||!inst.isModifiableClass(config))throw new IllegalStateException("Targets not modifiable");
            var patch=new Patch(slot,config);
            inst.addTransformer(patch,true);
            try {
                inst.retransformClasses(slot,config);
            } finally {
                inst.removeTransformer(patch);
            }
            if(patch.error!=null || patch.count!=2){
                inst.retransformClasses(slot,config);
                throw new IllegalStateException("Patch did not apply to both targets",patch.error);
            }
            getLogger().info("Applied 2 fixes in memory: decorative slot clicks and missing item categories. Nova JAR unchanged.");
            if (getServer().getPluginManager().isPluginEnabled("ViaVersion")) {
                new AddonAccess(this);
            }
        } catch(Exception | LinkageError err){
            getLogger().log(Level.SEVERE,"NovaFix disabled. No file changes made.",err);
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    private static final class Patch implements ClassFileTransformer {
        final Class<?> slot,config;
        volatile int count;
        volatile Throwable error;
        Patch(Class<?> slot,Class<?> config){this.slot=slot;this.config=config;}
        @Override public byte[] transform(ClassLoader loader,String name,Class<?> target,ProtectionDomain domain,byte[] input){
            if(target!=slot&&target!=config)return null;
            try{
                boolean click=target==slot;
                var cf=ClassFile.of(ClassFile.ClassHierarchyResolverOption.of(ClassHierarchyResolver.ofResourceParsing(loader)));
                var model=cf.parse(input);
                var method=model.methods().stream().filter(m->m.methodName().equalsString(click?"handleClick":"deserializeFirstOrNull")
                    &&m.methodType().equalsString(click?CLICK:READ)).findFirst().orElseThrow();
                var result=cf.transformClass(model,ClassTransform.transformingMethodBodies(m->m==method,new CodeTransform(){
                    @Override public void atStart(CodeBuilder b){
                        if(click)b.return_();
                        else guard(b);
                    }
                    @Override public void accept(CodeBuilder b,CodeElement e){if(!click)b.with(e);}
                }));
                count++;
                return result;
            }catch(Throwable t){error=t;return null;}
        }
        // Missing files become {}. Only the root read of nova:item_categories expects an optional array.
        private static void guard(CodeBuilder b){
            var next=b.newLabel();
            var key=ClassDesc.of("net.kyori.adventure.key.Key");
            var map=ClassDesc.of("java.util.Map");
            var list=ClassDesc.of("java.util.List");
            var bool=MethodTypeDesc.of(CD_boolean);
            b.aload(1).instanceOf(map).ifeq(next)
             .aload(1).checkcast(map).invokeinterface(map,"isEmpty",bool).ifeq(next)
             .aload(5).arraylength().iconst_1().if_icmpne(next)
             .aload(5).iconst_0().aaload().invokeinterface(list,"isEmpty",bool).ifeq(next)
             .ldc("nova:item_categories").aload(0).getfield(ClassDesc.of(CONFIG),"configId",key)
             .invokeinterface(key,"asString",MethodTypeDesc.of(CD_String))
             .invokevirtual(CD_String,"equals",MethodTypeDesc.of(CD_boolean,CD_Object))
             .ifeq(next).aconst_null().areturn().labelBinding(next);
        }
    }
}
