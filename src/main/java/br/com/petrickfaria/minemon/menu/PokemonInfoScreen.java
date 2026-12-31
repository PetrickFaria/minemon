package br.com.petrickfaria.minemon.menu;

import br.com.petrickfaria.minemon.entity.MinemonCreature;
import br.com.petrickfaria.minemon.network.MinemonNetwork;
import br.com.petrickfaria.minemon.pokec.PokemonEvolutionRules;
import br.com.petrickfaria.minemon.pokec.PokecSpecies;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import java.util.ArrayList;
import java.util.List;

/** Species-owned status panel for one domesticated Pokémon. */
public final class PokemonInfoScreen extends AbstractContainerScreen<PokemonInfoMenu> {
    private static final Identifier ICONS = Identifier.fromNamespaceAndPath("minecraft", "textures/gui/icons.png");
    static final String PERCEPTION_RANGE_LABEL = "Alc. Percepção";
    static final String ATTACK_RANGE_LABEL = "Alc. Ataque";
    private boolean choosingEvolution;
    private final List<Button> evolutionButtons = new ArrayList<>();
    private Button followButton;
    private Button sitButton;
    private Button freeButton;
    private BlackListScreen blackListOverlay;

    public PokemonInfoScreen(PokemonInfoMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 256;
        imageHeight = 260;
        inventoryLabelY = 500;
        titleLabelX = -1000;
    }

    @Override protected void init() {
        super.init();
        evolutionButtons.clear();
        int y = topPos + 174;
        followButton = addRenderableWidget(MinemonGui.button(leftPos + 14, y, 70, 20, Component.literal(
                menu.pokemon() != null && menu.pokemon().isOrderedToSit() ? "Seguir" : "Seguindo"),
                button -> sendButton(0)));
        sitButton = addRenderableWidget(MinemonGui.button(leftPos + 93, y, 70, 20, Component.literal(
                menu.pokemon() != null && menu.pokemon().isOrderedToSit() ? "Sentado" : "Sentar"),
                button -> sendButton(1)));
        freeButton = addRenderableWidget(MinemonGui.button(leftPos + 172, y, 70, 20,
                Component.literal(menu.pokemon() != null && menu.pokemon().isFreeMode() ? "Livre ✓" : "Livre"),
                button -> sendButton(2)));
        addRenderableWidget(MinemonGui.button(leftPos + 93, topPos + 198, 70, 18, Component.literal("Black List"),
                button -> sendButton(3)));
        MinemonCreature pokemon = menu.pokemon();
        List<PokecSpecies.Entry> options = menu.evolutionOptions();
        boolean ready = pokemon != null && !options.isEmpty()
                && pokemon.getPokemonLevel() >= PokemonEvolutionRules.requiredLevel(pokemon.getSpeciesSlug());
        if (ready) {
            addRenderableWidget(MinemonGui.button(leftPos + 83, topPos + 220, 90, 18, Component.literal("Evoluir"), button -> {
                if (options.size() == 1) sendButton(4);
                else {
                    choosingEvolution = !choosingEvolution;
                    evolutionButtons.forEach(option -> option.visible = choosingEvolution);
                }
            }));
            int optionY = topPos + 240;
            for (int i = 0; i < options.size(); i++) {
                final int index = i;
                Button choice = MinemonGui.button(leftPos + 8 + i * 80, optionY, 78, 18,
                        Component.literal(options.get(i).name()), button -> sendButton(4 + index));
                choice.visible = false;
                evolutionButtons.add(addRenderableWidget(choice));
            }
        }
        if (blackListOverlay != null) blackListOverlay.initializeOverlay(minecraft, width, height);
    }

    private void sendButton(int action) {
        if (action == 3) {
            MinemonNetwork.requestBlackList(menu.pokemon());
            return;
        }
        if (minecraft != null && minecraft.gameMode != null)
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, action);
    }

    public void openBlackList(int entityId, java.util.UUID uuid, java.util.Map<String, Boolean> overrides) {
        if (blackListOverlay == null)
            blackListOverlay = new BlackListScreen(this, entityId, uuid, overrides);
        else
            blackListOverlay.replaceOverrides(overrides);
        blackListOverlay.initializeOverlay(minecraft, width, height);
    }

    public void closeBlackListOverlay(BlackListScreen overlay) {
        if (blackListOverlay == overlay) blackListOverlay = null;
    }

    public void replaceBlackListOverrides(java.util.Map<String, Boolean> overrides) {
        if (blackListOverlay != null) blackListOverlay.replaceOverrides(overrides);
    }

    public boolean hasBlackListOverlay() { return blackListOverlay != null; }
    public BlackListScreen blackListOverlayForSmokeTest() { return blackListOverlay; }
    public MinemonCreature pokemonForSmokeTest() { return menu.pokemon(); }
    public String headerForSmokeTest() {
        MinemonCreature pokemon = menu.pokemon();
        PokecSpecies.Entry species = pokemon == null ? null : PokecSpecies.get(pokemon.getSpeciesSlug());
        return species == null ? "" : String.format(java.util.Locale.ROOT, "%03d - %s", species.number(), species.name());
    }
    public boolean evolveButtonAvailableForSmokeTest() {
        MinemonCreature pokemon = menu.pokemon();
        return pokemon != null && !menu.evolutionOptions().isEmpty()
                && pokemon.getPokemonLevel() >= PokemonEvolutionRules.requiredLevel(pokemon.getSpeciesSlug());
    }

    @Override protected void renderBg(GuiGraphics pose, float partialTick, int mouseX, int mouseY) {
        MinemonGui.panel(pose, leftPos, topPos, imageWidth, imageHeight);
        pose.fill(leftPos + 8, topPos + 34, leftPos + imageWidth - 8, topPos + 35, 0xFF647E92);
        MinemonCreature pokemon = menu.pokemon();
        if (pokemon == null) return;
        PokecSpecies.Entry species = PokecSpecies.get(pokemon.getSpeciesSlug());
        if (species == null) return;
        String title = String.format(java.util.Locale.ROOT, "%03d - %s", species.number(), species.name());
        MinemonGui.text(pose, font, title, leftPos + (imageWidth - font.width(title)) / 2.0F, topPos + 17, 0xFF303030);
        float maxHealth = pokemon.getMaxHealth();
        MinemonGui.text(pose, font, "Vida:", leftPos + 18, topPos + 44, 0xFF404040);
        float healthHeight=drawHeartValue(pose,leftPos+54,topPos+41,pokemon.getHealth(),maxHealth,false,188);
        int damageY=topPos+Math.max(58,(int)Math.ceil(41+healthHeight+5));
        MinemonGui.text(pose, font, "Dano:", leftPos + 18, damageY+2, 0xFF404040);
        float damageHeight=drawHeartValue(pose,leftPos+53,damageY,pokemon.pokemonAttackDamage(),
                pokemon.pokemonAttackDamage(),true,91);
        int detailsY=damageY+Math.max(13,(int)Math.ceil(damageHeight))+4;
        String stage = "Estágio: " + evolutionStage(pokemon.getSpeciesSlug());
        String rarity = "Raridade: " + Component.translatable("rarity.minemon_gen1."+br.com.petrickfaria.minemon.entity.PokemonProgression.rarityKey(pokemon.getPokemonRarity())).getString();
        MinemonGui.text(pose, font, fitText(stage, 118), leftPos + 18, detailsY, 0xFF404040);
        drawRightAligned(pose, fitText(rarity, 112), leftPos + imageWidth - 18, detailsY, 0xFF404040);
        String attackRange = ATTACK_RANGE_LABEL + ": " + formatRange(pokemon.attackRange());
        String perceptionRange = PERCEPTION_RANGE_LABEL + ": " + formatRange(pokemon.perceptionRange());
        MinemonGui.text(pose, font, fitText(attackRange, 118), leftPos + 18, detailsY + 11, 0xFF404040);
        drawRightAligned(pose, fitText(perceptionRange, 112), leftPos + imageWidth - 18, detailsY + 11, 0xFF404040);

        int barX = leftPos + 37, barY = topPos + Math.max(134,detailsY-topPos+31);
        int needed = pokemon.getPokemonXpToNextLevel();
        float progress = needed == 0 ? 1.0F : Math.min(1.0F, (float)(pokemon.getPokemonExperienceExact() / needed));
        pose.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("hud/experience_bar_background"), barX, barY, 182, 5);
        int fill = Math.round(progress * 182.0F);
        if (fill > 0) pose.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("hud/experience_bar_progress"), 182,5,0,0,barX,barY,fill,5);
        String level = "Nível " + pokemon.getPokemonLevel();
        MinemonGui.text(pose, font, level, leftPos + (imageWidth - font.width(level)) / 2.0F, barY - 12, 0xFF303030);
        String xp = needed == 0 ? "XP máximo" : pokemon.getPokemonExperienceText() + " / " + needed + " XP";
        MinemonGui.text(pose, font, xp, leftPos + (imageWidth - font.width(xp)) / 2.0F, barY + 8, 0xFF404040);
        List<PokecSpecies.Entry> options = menu.evolutionOptions();
        if (!options.isEmpty()) {
            int required = PokemonEvolutionRules.requiredLevel(pokemon.getSpeciesSlug());
            String line = "Evolui no nível " + required;
            MinemonGui.text(pose, font, line, leftPos + (imageWidth - font.width(line)) / 2.0F, barY + 18, 0xFF404040);
        }
    }

    private float drawHeartValue(GuiGraphics pose,int x,int y,double current,double maximum,boolean black,int maxWidth){
        int count=Math.max(1,(int)Math.ceil(maximum/2.0D));
        float scale=Math.max(0.65F,Math.min(1.0F,maxWidth/(Math.min(count,28)*9.0F)));
        int perRow=Math.max(1,(int)Math.floor(maxWidth/(9.0F*scale)));
        int rows=(count+perRow-1)/perRow;
        for(int i=0;i<count;i++){
            double hp=current-i*2.0D;
            int u=heartSpriteU(hp);
            int row=i/perRow,column=i%perRow;
            pose.pose().pushMatrix();pose.pose().translate(x+column*9.0F*scale,y+row*9.0F*scale);pose.pose().scale(scale,scale);
            pose.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace(
                    "hud/heart/" + (u == 52 ? "full" : u == 61 ? "half" : "container")),
                    0,0,9,9,black ? 0xff080808 : 0xffffffff);
            pose.pose().popMatrix();
        }
        return rows*9.0F*scale;
    }

    static int heartSpriteU(double remainingHealthPoints) {
        if (remainingHealthPoints >= 2.0D) return 52; // full heart
        if (remainingHealthPoints >= 1.0D) return 61; // half heart
        return 16; // empty outline
    }

    private static String formatRange(double range){
        String value=String.format(java.util.Locale.ROOT,"%.1f",range);
        return value.endsWith(".0")?value.substring(0,value.length()-2):value;
    }

    private String fitText(String text, int maxWidth) {
        String value = text == null ? "" : text;
        while (!value.isEmpty() && font.width(value) > maxWidth) value = value.substring(0, value.length() - 1);
        return value;
    }

    private void drawRightAligned(GuiGraphics pose, String text, int rightX, int y, int color) {
        MinemonGui.text(pose, font, text, rightX - font.width(text), y, color);
    }

    private static String evolutionStage(String slug) {
        boolean hasParent = PokecSpecies.get(slug) != null && PokecSpecies.get(slug).isEvolution();
        boolean hasChild = !PokemonEvolutionRules.nextForms(slug).isEmpty();
        boolean childHasChild = PokemonEvolutionRules.nextForms(slug).stream()
                .anyMatch(next -> !PokemonEvolutionRules.nextForms(next.slug()).isEmpty());
        if (!hasParent && childHasChild) return "Inicial";
        if (hasParent && hasChild) return "Intermediário";
        if (hasParent || hasChild) return "Final";
        return "Final";
    }

    @Override protected void renderLabels(GuiGraphics pose, int mouseX, int mouseY) { }
    @Override public void render(GuiGraphics pose, int mouseX, int mouseY, float partialTick) {

        MinemonCreature pokemon = menu.pokemon();
        if (pokemon != null) {
            if (followButton != null) followButton.setMessage(Component.literal(pokemon.isOrderedToSit() ? "Seguir" : "Seguindo"));
            if (sitButton != null) sitButton.setMessage(Component.literal(pokemon.isOrderedToSit() ? "Sentado" : "Sentar"));
            if (freeButton != null) freeButton.setMessage(Component.literal(pokemon.isFreeMode() ? "Livre ✓" : "Livre"));
        }
        super.render(pose, mouseX, mouseY, partialTick);
        renderTooltip(pose, mouseX, mouseY);
        if (blackListOverlay != null) blackListOverlay.render(pose, mouseX, mouseY, partialTick);
    }

    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x(), mouseY = event.y();
        int button = event.button();
        if (blackListOverlay != null) {
            blackListOverlay.mouseClicked(mouseX, mouseY, button);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
        double mouseX = event.x(), mouseY = event.y();
        int button = event.button();
        if (blackListOverlay != null) {
            blackListOverlay.mouseDragged(mouseX, mouseY, button, dragX, dragY);
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        double mouseX = event.x(), mouseY = event.y();
        int button = event.button();
        if (blackListOverlay != null) {
            blackListOverlay.mouseReleased(mouseX, mouseY, button);
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double delta) {
        if (blackListOverlay != null) {
            blackListOverlay.mouseScrolled(mouseX, mouseY, delta);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, delta);
    }

    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        int keyCode = event.key(), scanCode = event.scancode(), modifiers = event.modifiers();
        if (blackListOverlay != null) {
            blackListOverlay.keyPressed(keyCode, scanCode, modifiers);
            return true;
        }
        return super.keyPressed(event);
    }
}
