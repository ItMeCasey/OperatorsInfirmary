package com.itmecasey.oi.neoforge.compat.jei;

import com.itmecasey.barelycore.api.compat.BarelyCoreMods;
import com.itmecasey.oi.neoforge.Ids;
import com.itmecasey.oi.neoforge.compat.ViewerPages;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** JEI finds this class by its annotation. BEI runs JEI plugins too and has its own plugin here, so with BEI this does nothing. */
@JeiPlugin
public class OiJeiPlugin implements IModPlugin {
    private static final IRecipeType<ViewerPages.Chest> CHESTS = IRecipeType.create(Ids.id("chest_loot"), ViewerPages.Chest.class);

    @Override
    public Identifier getPluginUid() {
        return Ids.id("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        if (!BarelyCoreMods.isLoaded("bei")) {
            registration.addRecipeCategories(new Category(registration.getJeiHelpers().getGuiHelper()));
        }
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        if (BarelyCoreMods.isLoaded("bei")) {
            return;
        }
        registration.addRecipes(CHESTS, ViewerPages.chests());
        for (String name : ViewerPages.names()) {
            registration.addItemStackInfo(ViewerPages.stack(name), ViewerPages.lines(name).toArray(Component[]::new));
        }
    }

    private static final class Category implements IRecipeCategory<ViewerPages.Chest> {
        private final IDrawable icon;

        Category(IGuiHelper gui) {
            icon = gui.createDrawableItemStack(ViewerPages.chestIcon());
        }

        @Override
        public IRecipeType<ViewerPages.Chest> getRecipeType() {
            return CHESTS;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("oi.viewer.chests");
        }

        @Override
        public int getWidth() {
            return ViewerPages.COLUMNS * 18;
        }

        @Override
        public int getHeight() {
            return ViewerPages.ROWS * 18 + 12;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, ViewerPages.Chest page, IFocusGroup focuses) {
            for (int i = 0; i < page.items().size(); i++) {
                builder.addOutputSlot(i % ViewerPages.COLUMNS * 18 + 1, 12 + i / ViewerPages.COLUMNS * 18 + 1).setStandardSlotBackground().add(page.items().get(i));
            }
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder builder, ViewerPages.Chest page, IFocusGroup focuses) {
            builder.addText(page.title(), getWidth(), 10);
        }

        @Override
        public Identifier getIdentifier(ViewerPages.Chest page) {
            return page.id();
        }
    }
}
