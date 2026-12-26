package local.novafix.emi;
import java.util.*;
import java.lang.reflect.Proxy;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import dev.emi.emi.api.*;
import dev.emi.emi.api.stack.*;
import dev.emi.emi.api.recipe.*;
public class Check {
 public static void main(String[] args) {
  SharedConstants.tryDetectVersion();Bootstrap.bootStrap();net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(net.minecraft.data.registries.VanillaRegistries.createWorldLookup()).forEach(x->x.apply());
  var stacks=new ArrayList<EmiStack>();var recipes=new ArrayList<EmiRecipe>();
  var registry=(EmiRegistry)Proxy.newProxyInstance(Check.class.getClassLoader(),new Class[]{EmiRegistry.class},(p,m,a)->{
    if(m.getName().equals("addEmiStack")) stacks.add((EmiStack)a[0]);
    else if(m.getName().equals("addRecipe")) recipes.add((EmiRecipe)a[0]);
    return null;
  });
  GardenEmi.recipes(registry);
  if(stacks.size()!=6||recipes.size()!=6)throw new AssertionError();
  for(var i:stacks)for(var j:stacks)if(i.isEqual(EmiStack.of(j.getItemStack()))!=(i==j))throw new AssertionError("identity");
  for(var r:recipes) System.out.println(r.getId()+" inputs="+r.getInputs().size()+" outputs="+r.getOutputs().size()+" width="+r.getDisplayWidth());
  if(recipes.get(0).getOutputs().getFirst().getChance()!=.25f||recipes.get(1).getOutputs().getFirst().getAmount()!=2||recipes.get(5).getInputs().size()!=3)throw new AssertionError();
    stacks.clear();recipes.clear();
  new Bridge().load(registry,id->true);
  System.out.println("items="+stacks.size()+" recipes="+recipes.size());
  var counts=recipes.stream().collect(java.util.stream.Collectors.groupingBy(r->r.getCategory().getId(),java.util.stream.Collectors.counting()));
  System.out.println(counts);
  if(stacks.size()!=468||recipes.size()!=561||counts.size()!=9||recipes.stream().map(EmiRecipe::getId).distinct().count()!=561)throw new AssertionError();
  for(var recipe:recipes)if(recipe.getInputs().isEmpty()||recipe.getOutputs().isEmpty()||recipe.getOutputs().getFirst().isEmpty())throw new AssertionError(recipe.getId());
  for(var s:stacks)if(!s.isEqual(EmiStack.of(s.getItemStack()))||s.isEqual(EmiStack.of(net.minecraft.world.item.Items.SHULKER_SHELL)))throw new AssertionError("identity");
  stacks.clear();recipes.clear();
    new Bridge().load(registry,id->id.getNamespace().equals("jetpacks"));
  if(stacks.size()!=8||recipes.stream().anyMatch(r->!r.getId().getPath().startsWith("jetpacks/")))throw new AssertionError();
  for(var s:stacks)for(var t:stacks)if(EmiStack.of(s.getItemStack()).isEqual(t)!=(s==t))throw new AssertionError("reverse comparison");
  stacks.clear();recipes.clear();
  new Bridge().load(registry,id->false);
  if(!stacks.isEmpty()||!recipes.isEmpty())throw new AssertionError();
  System.out.println("EMI_OK");
 }
}
