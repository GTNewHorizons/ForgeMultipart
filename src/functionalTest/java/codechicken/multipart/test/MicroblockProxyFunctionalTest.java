package codechicken.multipart.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraftforge.oredict.OreDictionary;

import org.junit.jupiter.api.Test;

import codechicken.microblock.MicroRecipe$;
import codechicken.microblock.handler.MicroblockMod;
import codechicken.microblock.handler.MicroblockProxy;
import codechicken.microblock.handler.MicroblockProxy_clientImpl;
import codechicken.microblock.handler.MicroblockProxy_serverImpl;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.registry.GameRegistry;

class MicroblockProxyFunctionalTest {

    @Test
    void dedicatedServerInjectsTheServerProxyAndStripsClientMembers() throws Exception {
        assertSame(MicroblockProxy_serverImpl.class, injectedProxy(MicroblockMod.class).getClass());
        assertEquals(0, MicroblockProxy_clientImpl.class.getDeclaredMethods().length);
        for (Method method : MicroblockProxy.class.getDeclaredMethods()) {
            assertFalse(method.getName().startsWith("renderBlocks"), method.toString());
        }

        assertNotNull(MicroblockProxy.itemMicro());
        assertNotNull(MicroblockProxy.sawStone());
        assertNotNull(MicroblockProxy.sawIron());
        assertNotNull(MicroblockProxy.sawDiamond());
        assertNotNull(MicroblockProxy.stoneRod());
    }

    @Test
    void registersItemsOreAndRecipes() {
        assertFalse(Loader.isModLoaded("dreamcraft"));
        assertSame(MicroblockProxy.itemMicro(), GameRegistry.findItem("ForgeMicroblock", "microblock"));
        assertSame(MicroblockProxy.sawStone(), GameRegistry.findItem("ForgeMicroblock", "sawStone"));
        assertSame(MicroblockProxy.sawIron(), GameRegistry.findItem("ForgeMicroblock", "sawIron"));
        assertSame(MicroblockProxy.sawDiamond(), GameRegistry.findItem("ForgeMicroblock", "sawDiamond"));
        assertSame(MicroblockProxy.stoneRod(), GameRegistry.findItem("ForgeMicroblock", "stoneRod"));

        assertTrue(containsItem(OreDictionary.getOres("rodStone"), MicroblockProxy.stoneRod()));

        @SuppressWarnings("unchecked")
        List<IRecipe> recipes = CraftingManager.getInstance().getRecipeList();
        int microRecipe = recipes.indexOf(MicroRecipe$.MODULE$);
        int stoneRod = recipeIndex(recipes, MicroblockProxy.stoneRod(), 4);
        int sawStone = recipeIndex(recipes, MicroblockProxy.sawStone(), 1);
        int sawIron = recipeIndex(recipes, MicroblockProxy.sawIron(), 1);
        int sawDiamond = recipeIndex(recipes, MicroblockProxy.sawDiamond(), 1);
        assertTrue(microRecipe >= 0);
        assertTrue(stoneRod >= 0);
        assertTrue(sawStone >= 0);
        assertTrue(sawIron >= 0);
        assertTrue(sawDiamond >= 0);
    }

    static Object injectedProxy(Class<?> mod) throws Exception {
        Field field = mod.getDeclaredField("proxy");
        field.setAccessible(true);
        return field.get(null);
    }

    private static boolean containsItem(List<ItemStack> stacks, Item item) {
        for (ItemStack stack : stacks) {
            if (stack.getItem() == item) {
                return true;
            }
        }
        return false;
    }

    private static int recipeIndex(List<IRecipe> recipes, Item item, int stackSize) {
        for (int index = 0; index < recipes.size(); index++) {
            ItemStack output = recipes.get(index).getRecipeOutput();
            if (output != null && output.getItem() == item && output.stackSize == stackSize) {
                return index;
            }
        }
        return -1;
    }
}
