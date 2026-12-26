package local.novafix.emi;

import com.google.gson.*;
import dev.emi.emi.api.*;
import dev.emi.emi.api.recipe.*;
import dev.emi.emi.api.stack.*;
import dev.emi.emi.api.widget.WidgetHolder;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.level.material.Fluids;

public final class Bridge implements EmiPlugin {
    static final Comparison MODEL=Comparison.compareData(s->s.getItemStack().get(DataComponents.ITEM_MODEL));
    static Identifier key(String path){return Identifier.fromNamespaceAndPath("novafix",path);}
    private final Map<String,EmiStack> models=new LinkedHashMap<>();
    private final Map<String,EmiRecipeCategory> categories=new HashMap<>();
    private static BufferedReader resource(String path){
        return new BufferedReader(new InputStreamReader(Objects.requireNonNull(
            Bridge.class.getResourceAsStream("/"+path)),StandardCharsets.UTF_8));
    }
    @Override public void register(EmiRegistry registry){
        GardenEmi.register(registry);
        var manager=Minecraft.getInstance().getResourceManager();
        load(registry,id->manager.getResource(id).isPresent());
    }
    void load(EmiRegistry registry,Predicate<Identifier> available){
        models.clear();categories.clear();
        try(var mappings=resource("novafix-models.txt");var recipes=resource("novafix-recipes.json")){
            for(String row:mappings.lines().toList()){
                String[] parts=row.split(" ");
                Identifier model=Identifier.parse(parts[2]);
                if(!available.test(Identifier.fromNamespaceAndPath(model.getNamespace(),"items/"+model.getPath()+".json")))continue;
                ItemStack item=new ItemStack(BuiltInRegistries.ITEM.getOptional(Identifier.parse(parts[1])).orElseThrow());
                item.set(DataComponents.ITEM_MODEL,model);
                String suffix=parts[0].replace(':','.');
                Component name;
                String path=model.getPath();
                if(path.endsWith("_cable_facade")){
                    String block=path.substring(0,path.length()-"_cable_facade".length());
                    name=Component.translatableWithFallback("item.logistics.cable_facade","%s Cable Facade",
                        Component.translatableWithFallback("block.minecraft."+block,block.replace('_',' ')));
                }else if(path.equals("cable_attachment")){
                    name=Component.literal("电缆连接件");
                }else{
                    String prefix=net.minecraft.locale.Language.getInstance().has("block."+suffix)?"block.":"item.";
                    name=Component.translatableWithFallback(prefix+suffix,path.replace('_',' '));
                }
                item.set(DataComponents.ITEM_NAME,name);
                var stack=EmiStack.of(item).comparison(MODEL);
                models.put(parts[0],stack);
                registry.addEmiStack(stack);
            }
            if(models.isEmpty())return;
            for(var entry:JsonParser.parseReader(recipes).getAsJsonArray()){
                var data=entry.getAsJsonObject();
                try{add(registry,data);}
                catch(MissingModel absent){/* A recipe can require another, uninstalled addon. */}
            }
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    private static final class MissingModel extends RuntimeException{
        MissingModel(String id){super(id);}
    }
    private EmiStack stack(String id){
        if(!id.startsWith("minecraft:")){
            var s=models.get(id);
            if(s==null)throw new MissingModel(id);
            return s.copy();
        }
        if(id.startsWith("minecraft:potion[")&&id.contains("minecraft:water"))
            return EmiStack.of(PotionContents.createItemStack(Items.POTION,Potions.WATER));
        return EmiStack.of(BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElseThrow(()->new IllegalArgumentException(id)));
    }
    private EmiIngredient ingredient(JsonElement value){
        if(!value.isJsonArray())return stack(value.getAsString());
        List<EmiIngredient> choices=new ArrayList<>();
        for(var entry:value.getAsJsonArray())choices.add(stack(entry.getAsString()));
        return EmiIngredient.of(choices);
    }
    static int number(JsonObject data,String name,int fallback){
        return data.has(name)?data.get(name).getAsInt():fallback;
    }
    private void add(EmiRegistry registry,JsonObject d){
        String kind=d.get("kind").getAsString(), result=d.get("result").getAsString();
        List<EmiIngredient> slots=new ArrayList<>();
        List<EmiStack> products=new ArrayList<>();
        String note=d.has("time")?number(d,"time",0)+" ticks":"";
        if(kind.equals("electric_brewing_stand")){
            d.getAsJsonArray("inputs").forEach(x->slots.add(ingredient(x)));
            var effect=BuiltInRegistries.MOB_EFFECT.get(Identifier.parse(result)).orElseThrow();
            var potion=new ItemStack(Items.POTION);
            potion.set(DataComponents.POTION_CONTENTS,PotionContents.EMPTY.withEffectAdded(
                new MobEffectInstance(effect,number(d,"default_time",1))));
            products.add(EmiStack.of(potion));
            note="基础效果 · "+(d.has("default_time")?number(d,"default_time",0)/20+" 秒":"瞬间");
        }else{
            products.add(stack(result).setAmount(number(d,"amount",1)));
            if(kind.equals("shaped")){
                var ingredients=d.getAsJsonObject("ingredients");
                for(var line:d.getAsJsonArray("shape")){
                    String row=line.getAsString();
                    for(int i=0;i<3;i++){
                        if(i>=row.length()||!ingredients.has(row.substring(i,i+1)))slots.add(EmiStack.EMPTY);
                        else slots.add(ingredient(ingredients.get(row.substring(i,i+1))));
                    }
                }
            }else if(kind.equals("shapeless")){
                d.getAsJsonObject("ingredients").entrySet().forEach(e->{
                    for(int i=0;i<e.getValue().getAsInt();i++)slots.add(stack(e.getKey()));
                });
            }else{
                slots.add(ingredient(d.get("input")));
                if(kind.equals("fluid_infuser")){
                    boolean insert=d.get("mode").getAsString().equals("INSERT");
                    int mb=number(d,"fluid_amount",0);
                    var fluid=EmiStack.of(d.get("fluid_type").getAsString().equals("WATER")?Fluids.WATER:Fluids.LAVA,81L*mb);
                    if(insert)slots.add(fluid);else products.add(fluid);
                    note=(insert?"注入 ":"抽取 ")+mb+" mB · "+note;
                }
            }
        }
        String station=switch(kind){
            case "shaped","shapeless"->"minecraft:crafting_table";
            case "furnace"->"minecraft:furnace";
            case "plate","gear"->"machines:mechanical_press";
            default->"machines:"+kind;
        };
        var category=categories.computeIfAbsent(kind,k->{
            var icon=stack(station);
            String label=switch(k){
                case "shaped"->"工作台 · 有序";
                case "shapeless"->"工作台 · 无序";
                case "furnace"->"熔炉";
                case "gear"->"机械压力机 · 齿轮";
                case "plate"->"机械压力机 · 板材";
                case "crystallizer"->"结晶器";
                case "fluid_infuser"->"流体灌注机";
                case "electric_brewing_stand"->"电动酿造台";
                case "pulverizer"->"粉碎机";
                default->throw new IllegalArgumentException(k);
            };
            var cat=new EmiRecipeCategory(key(k),icon){
                @Override public Component getName(){return Component.literal("Nova · "+label);}
            };
            registry.addCategory(cat);registry.addWorkstation(cat,icon);return cat;
        });
        registry.addRecipe(new Display(category,key(d.get("id").getAsString()),slots,products,note,kind.startsWith("shape")));
    }
    static final class Display extends BasicEmiRecipe{
        final List<EmiIngredient> slots;
        final String note;
        final boolean grid;
        Display(EmiRecipeCategory category,Identifier id,List<EmiIngredient> slots,List<EmiStack> products,String note,boolean grid){
            super(category,id,150,grid?58:72);
            this.slots=slots;this.note=note;this.grid=grid;
            for(var s:slots)if(!s.isEmpty())inputs.add(s);
            outputs.addAll(products);
        }
        public void addWidgets(WidgetHolder widgets){
            for(int i=0;i<(grid?9:slots.size());i++){
                var stack=i<slots.size()?slots.get(i):EmiStack.EMPTY;
                widgets.addSlot(stack,6+18*(i%3),(grid?2:12)+18*(i/3));
            }
            widgets.addFillingArrow(70,grid?21:13,1200);
            for(int i=0;i<outputs.size();i++)widgets.addSlot(outputs.get(i),103+i*20,grid?20:12).recipeContext(this);
            if(!note.isEmpty())widgets.addText(Component.literal(note),6,54,0xff777777,false);
        }
    }
}
