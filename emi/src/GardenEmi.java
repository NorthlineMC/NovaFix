package local.novafix.emi;

import dev.emi.emi.api.*;
import dev.emi.emi.api.recipe.EmiWorldInteractionRecipe;
import dev.emi.emi.api.stack.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.*;

final class GardenEmi {
    private static Identifier key(String path) {
        return Identifier.fromNamespaceAndPath("dewgarden",path);
    }
    private static final Comparison MODEL = Comparison.compareData(
        stack -> stack.getItemStack().get(DataComponents.ITEM_MODEL));
    private static EmiStack garden(EmiRegistry registry,String path,String name) {
        ItemStack item = new ItemStack(Items.SHULKER_SHELL);
        item.set(DataComponents.ITEM_MODEL,key(path));
        item.set(DataComponents.ITEM_NAME,Component.literal(name));
        EmiStack stack = EmiStack.of(item).comparison(MODEL);
        registry.addEmiStack(stack);
        return stack;
    }
    static void register(EmiRegistry registry) {
        var resources = Minecraft.getInstance().getResourceManager();
        if(resources.getResource(key("items/stew.json")).isEmpty()) return;
        recipes(registry);
    }
    static void recipes(EmiRegistry registry) {
        var sunSeed=garden(registry,"sun_seed","灯笼茄种子");
        var moonSeed=garden(registry,"moon_seed","月白萝种子");
        var sun=garden(registry,"sun","灯笼茄");
        var moon=garden(registry,"moon","月白萝");
        var roast=garden(registry,"roast","烤灯笼茄");
        var stew=garden(registry,"stew","双蔬暖汤");
        grow(registry,"sun",Items.WHEAT,sunSeed,sun);
        grow(registry,"moon",Items.BEETROOT,moonSeed,moon);
        var fire=EmiIngredient.of(java.util.List.of(EmiStack.of(Items.CAMPFIRE),EmiStack.of(Items.SOUL_CAMPFIRE)));
        registry.addRecipe(EmiWorldInteractionRecipe.builder().id(key("roast"))
            .leftInput(sun).rightInput(fire,true)
            .output(roast,w->w.appendTooltip(Component.literal("手持灯笼茄右键点燃的营火。恢复 4 点饥饿值。"))).build());
        registry.addRecipe(EmiWorldInteractionRecipe.builder().id(key("stew"))
            .leftInput(sun).leftInput(moon).leftInput(EmiStack.of(Items.BOWL))
            .rightInput(fire,true)
            .output(stew,w->w.appendTooltip(Component.literal("两种蔬菜放背包，持普通碗右键点燃的营火。恢复 9 点饥饿值，返还碗。"))).build());
    }
    private static void grow(EmiRegistry r,String id,Item source,EmiStack seed,EmiStack produce){
        r.addRecipe(EmiWorldInteractionRecipe.builder().id(key("forage/"+id))
            .leftInput(EmiStack.of(source)).rightInput(EmiStack.of(Items.FARMLAND),true)
            .output(seed.copy().setChance(0.25f),w->w.appendTooltip(Component.literal("手动收割成熟作物时有 25% 概率额外获得。")))
            .supportsRecipeTree(false).build());
        r.addRecipe(EmiWorldInteractionRecipe.builder().id(key("plant/"+id))
            .leftInput(seed).rightInput(EmiStack.of(Items.FARMLAND),true)
            .output(produce.copy().setAmount(2),w->w.appendTooltip(Component.literal("播种后等待成熟，手动收获。可用骨粉催熟。")))
            .output(seed.copy().setAmount(2)).build());
    }
}
