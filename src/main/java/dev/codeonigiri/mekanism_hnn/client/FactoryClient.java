package dev.codeonigiri.mekanism_hnn.client;

import dev.codeonigiri.mekanism_hnn.FactoryBlockEntity;
import dev.codeonigiri.mekanism_hnn.FactoryMenu;
import dev.codeonigiri.mekanism_hnn.MekanismHnn;
import java.util.List;

import dev.codeonigiri.mek_tier_lib.client.FactoryScrollAccess;
import dev.codeonigiri.mek_tier_lib.mixin.client.SlotPositionAccessor;
import mekanism.client.gui.element.GuiElement;
import dev.codeonigiri.mek_tier_lib.client.FactoryScrollLayout;
import net.minecraft.world.inventory.Slot;
import mekanism.client.gui.GuiConfigurableTile;
import mekanism.client.gui.element.GuiInsetElement;
import mekanism.client.gui.element.window.GuiWindow;
import mekanism.client.gui.element.button.MekanismButton;
import mekanism.client.gui.element.scroll.GuiScrollBar;
import mekanism.common.inventory.container.SelectedWindowData.WindowType;
import mekanism.client.SpecialColors;
import mekanism.client.render.MekanismRenderer;
import mekanism.common.MekanismLang;
import mekanism.common.util.text.BooleanStateDisplay.OnOff;
import mekanism.common.util.text.TextUtils;
import mekanism.client.gui.element.tab.GuiEnergyTab;
import mekanism.common.inventory.container.slot.IVirtualSlot;
import mekanism.common.inventory.container.slot.SlotOverlay;
import mekanism.client.gui.element.bar.GuiBar;
import mekanism.client.gui.element.bar.GuiVerticalPowerBar;
import mekanism.client.gui.element.progress.GuiProgress;
import mekanism.client.gui.element.progress.ProgressType;
import mekanism.client.gui.element.slot.GuiSlot;
import mekanism.client.gui.element.slot.SlotType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

@Mod.EventBusSubscriber(modid = MekanismHnn.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class FactoryClient {
    @SubscribeEvent public static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> MenuScreens.register(MekanismHnn.FACTORY_MENU.get(), FactoryScreen::new));
        MinecraftForge.EVENT_BUS.addListener(FactoryClient::explainModel);
    }

    private static final ResourceLocation COMPOSITE = new ResourceLocation("extrahnn", "extra_data_model");

    private static void explainModel(ItemTooltipEvent event) {
        if (COMPOSITE.equals(BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem()))) {
            event.getToolTip().add(text("compound"));
        }
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.mekanism_hnn." + key, args);
    }

    private static final class FactoryScreen extends GuiConfigurableTile<FactoryBlockEntity, FactoryMenu> implements FactoryScrollAccess {
        private static final SlotType[] TYPES = {SlotType.INPUT, SlotType.INPUT_2, SlotType.OUTPUT_2, SlotType.OUTPUT};
        private boolean dragging;
        private DropWindow picker;

        FactoryScreen(FactoryMenu menu, Inventory inv, Component title) {
            super(menu, inv, title);
            imageWidth = menu.width;
            imageHeight = menu.inventoryY + 82;
            titleLabelY = 4;
            inventoryLabelX = (imageWidth - 160) / 2;
            inventoryLabelY = menu.inventoryY - 12;
            dynamicSlots = false;
        }

        private boolean send(int command) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, command);
            return true;
        }

        private Component summary(boolean compact) {
            int running = 0;
            for (int i = 0; i < menu.lanes; i++) if (menu.status(i) == 0) running++;
            return compact ? Component.literal(running + "/" + menu.lanes + "  " + menu.used() + " FE/t")
                    : text("summary", running, menu.lanes - running, menu.used());
        }

        private Component energyTooltip() {
            return Component.literal(TextUtils.format(menu.energy()) + " / " + TextUtils.format(menu.capacity()) + " FE");
        }

        @Override protected void addGuiElements() {
            super.addGuiElements();
            dragging = false;
            // GuiSortingTab requires TileEntityFactory; use the same Mekanism tab with our menu's toggle.
            if (menu.lanes > 1) addElement(new GuiInsetElement<FactoryMenu>(ResourceLocation.parse("mekanism:gui/sorting.png"),
                    this, menu, -26, 62, 35, 18, true) {
                @Override protected void colorTab(GuiGraphics g) { MekanismRenderer.color(g, SpecialColors.TAB_FACTORY_SORT); }
                @Override public void drawBackground(GuiGraphics g, int x, int y, float tick) {
                    super.drawBackground(g, x, y, tick);
                    drawTextScaledBound(g, OnOff.of(menu.sorting()).getTextComponent(), relativeX + 3, relativeY + 24, titleTextColor(), 21);
                }
                @Override public void renderToolTip(GuiGraphics g, int x, int y) {
                    displayTooltips(g, x, y, MekanismLang.AUTO_SORT.translate());
                }
                @Override public void onClick(double x, double y, int button) { send(FactoryMenu.SORT); }
            });
            addElement(new GuiEnergyTab(this, () -> List.of(summary(false), energyTooltip())));
            addElement(new GuiVerticalPowerBar(this, new GuiBar.IBarInfoHandler() {
                @Override public double getLevel() { return (double) menu.energy() / Math.max(1, menu.capacity()); }
                @Override public Component getTooltip() { return energyTooltip(); }
            }, imageWidth - 12, 16, 92));
            int playerStart = menu.slots.size() - 36;
            for (int i = 0; i < menu.slots.size(); i++) {
                var slot = menu.slots.get(i);
                if (!slot.isActive() || slot instanceof IVirtualSlot) continue;
                SlotType type = i >= playerStart ? SlotType.NORMAL :
                        menu.simulation ? TYPES[i % 4] : i % 2 == 0 ? SlotType.INPUT : SlotType.OUTPUT;
                GuiSlot widget = addElement(new GuiSlot(type, this, slot.x - 1, slot.y - 1));
                if (i < playerStart) {
                    int role = menu.simulation ? i % 4 : 4 + i % 2;
                    int parts = menu.simulation ? 4 : 2;
                    int columnSlot = i - menu.firstLane() * parts;
                    widget.hover((s, g, mx, my) -> {
                        int lane = menu.firstLane() + columnSlot / parts;
                        if (role == 0 && menu.modelSource(lane) >= 0 && menu.modelSource(lane) != lane) {
                            s.displayTooltips(g, mx, my, text("borrow", menu.modelSource(lane) + 1));
                        } else if (!menu.slots.get(columnSlot + menu.firstLane() * parts).hasItem()) {
                            s.displayTooltips(g, mx, my, text("slot." + role));
                        }
                    });
                }
            }
            for (int i = 0; i < menu.columns; i++) {
                int col = i, x = menu.laneX(col);
                GuiProgress progress = addElement(new GuiProgress(() -> menu.progress(menu.firstLane() + col) / 100D, ProgressType.DOWN, this, x + 4, 52) {
                    @Override public boolean isValidClickButton(int button) { return button == 0 || button == 1; }
                    @Override public void onClick(double mx, double my, int button) {
                        configure(col);
                    }
                    @Override public void renderToolTip(GuiGraphics g, int mx, int my) {
                        int lane = menu.firstLane() + col;
                        var hint = text(menu.simulation ? menu.training(lane) ? "inference" : "train" : menu.applied ? "card" : "select");
                        if (menu.simulation && menu.lanes > 1) {
                            hint = hint.copy().append("\n").append(text(menu.modelSource(lane) == lane ? "unshare" : "share"));
                        }
                        displayTooltips(g, mx, my, text("lane", lane + 1, text("status." + menu.status(lane)), menu.progress(lane), hint));
                    }
                });
                progress.active = true;
                if (!menu.simulation) {
                    addElement(new GuiSlot(SlotType.INPUT_2, this, x - 1, 33).with(SlotOverlay.SELECT).stored(() -> menu.prediction(menu.firstLane() + col))
                            .hover((s, g, mx, my) -> s.displayTooltips(g, mx, my, filterTooltip(menu.prediction(menu.firstLane() + col)))).click((b, mx, my) -> configure(col)));
                    addElement(new GuiSlot(SlotType.OUTPUT_2, this, x - 1, 72).with(SlotOverlay.SELECT).stored(() -> menu.choice(menu.firstLane() + col))
                            .hover((s, g, mx, my) -> s.displayTooltips(g, mx, my, filterTooltip(menu.choice(menu.firstLane() + col)))).click((b, mx, my) -> configure(col)));
                }
            }
        }

        private boolean configure(int column) {
            return send((hasShiftDown() ? FactoryMenu.CLEAR : FactoryMenu.CONFIGURE) + column);
        }

        @Override public void containerTick() {
            super.containerTick();
            if (menu.editingLane() < 0) {
                if (picker != null) {
                    if (getWindows().contains(picker)) picker.close();
                    picker = null;
                }
            } else if (picker == null) {
                var drops = menu.candidates();
                if (!drops.isEmpty()) {
                    picker = new DropWindow(drops, (drops.size() + 5) / 6);
                    addWindow(picker);
                }
            }
        }

        private final class DropWindow extends GuiWindow {
            private final GuiScrollBar scroll;
            private final Component title = text("choose", menu.editingLane() + 1);
            private MekanismButton bulkButton;
            private boolean bulk;

            DropWindow(List<ItemStack> drops, int rows) {
                super(FactoryScreen.this, (imageWidth - 138) / 2, 40, 138,
                        (menu.supportsBulk() ? 64 : 46) + 18 * Math.min(rows, 4), WindowType.UNSPECIFIED);
                interactionStrategy = InteractionStrategy.NONE;
                if (menu.supportsBulk()) {
                    bulkButton = addChild(new MekanismButton(gui(), relativeX + 7, relativeY + height - 41, width - 14, 16,
                            text("bulk", OnOff.of(false).getTextComponent()), () -> {
                                bulk = !bulk;
                                bulkButton.setMessage(text("bulk", OnOff.of(bulk).getTextComponent()));
                                send(FactoryMenu.BULK);
                            }, (s, g, x, y) -> s.displayTooltips(g, x, y, text("bulk_hint"))));
                }
                addChild(new MekanismButton(gui(), relativeX + 7, relativeY + height - 23, width - 14, 16,
                        text("none"), () -> send(FactoryMenu.RESET), null));
                scroll = rows > 4 ? addChild(new GuiScrollBar(gui(), relativeX + 118, relativeY + 19, 72, () -> rows, () -> 4)) : null;
                int left = relativeX + (scroll != null ? 7 : (width - 18 * Math.min(6, drops.size())) / 2);
                for (int i = 0; i < Math.min(24, drops.size()); i++) {
                    int cell = i;
                    addChild(new GuiSlot(SlotType.NORMAL, gui(), left + i % 6 * 18, relativeY + 19 + i / 6 * 18)
                            .setRenderHover(true).stored(() -> index(cell) < drops.size() ? drops.get(index(cell)) : ItemStack.EMPTY)
                            .hover((s, g, mx, my) -> {
                                if (index(cell) < drops.size()) s.displayTooltips(g, mx, my, drops.get(index(cell)).getHoverName());
                            })
                            .click((b, x, y) -> index(cell) < drops.size() && send(FactoryMenu.CHOOSE + index(cell))));
                }
            }

            private int index(int cell) { return cell + (scroll == null ? 0 : scroll.getCurrentSelection() * 6); }

            @Override public boolean mouseScrolled(double x, double y, double delta) {
                return scroll != null && scroll.adjustScroll(delta);
            }

            @Override public void renderForeground(GuiGraphics g, int x, int y) {
                super.renderForeground(g, x, y);
                drawTitleText(g, title, 7);
            }

            @Override public void close() {
                if (menu.editingLane() >= 0) send(FactoryMenu.CANCEL);
                super.close();
            }
        }

        private List<Component> filterTooltip(ItemStack stack) {
            var hint = text(menu.applied ? "card" : "select");
            return stack.isEmpty() ? List.of(hint) : List.of(stack.getHoverName(), hint);
        }


        @Override public boolean mekTierLib$hasProcessScroll() { return menu.lanes > menu.columns; }
        @Override public boolean mekTierLib$isProcessSlot(Slot slot) { return slot.index < menu.lanes * (menu.simulation ? 4 : 2); }
        @Override public boolean mekTierLib$isProcessSlotVisible(Slot slot) { return slot.isActive(); }
        @Override public boolean mekTierLib$isProcessWidget(GuiElement widget) {
            return !widget.isOverlay && (widget instanceof GuiSlot || widget instanceof GuiProgress) && widget.getRelativeY() < 108;
        }
        @Override public int mekTierLib$getGuiLeft() { return leftPos; }
        @Override public int mekTierLib$getGuiTop() { return topPos; }
        @Override public int mekTierLib$getTrackLeft() { return menu.laneX(0) - 1; }
        @Override public int mekTierLib$getTrackRight() { return menu.laneX(menu.columns - 1) + 17; }
        @Override public int mekTierLib$getTrackY() { return inventoryLabelY - FactoryScrollLayout.INVENTORY_Y_OFFSET + 3; }
        private int trackWidth() { return mekTierLib$getTrackRight() - mekTierLib$getTrackLeft(); }
        @Override public int mekTierLib$getThumbWidth() { return Math.max(12, trackWidth() * menu.columns / menu.lanes); }
        private int travel() { return trackWidth() - mekTierLib$getThumbWidth(); }
        @Override public int mekTierLib$getThumbLeft() {
            return mekTierLib$getTrackLeft() + Math.round((float) travel() * menu.firstLane() / (menu.lanes - menu.columns));
        }
        @Override public boolean mekTierLib$isProcessArea(double x, double y) {
            return picker == null && mekTierLib$hasProcessScroll() && getWindowHovering(x, y) == null
                    && x >= leftPos + mekTierLib$getTrackLeft() && x < leftPos + mekTierLib$getTrackRight()
                    && y >= topPos + 10 && y <= topPos + mekTierLib$getTrackY() + 5;
        }
        @Override public boolean mekTierLib$isScrollTrack(double x, double y) {
            return mekTierLib$isProcessArea(x, y) && y >= topPos + mekTierLib$getTrackY() - 2;
        }
        @Override public void mekTierLib$startScrollDrag() { dragging = true; }
        @Override public boolean mekTierLib$isScrollDragging() { return dragging; }
        @Override public void mekTierLib$stopScrollDrag() { dragging = false; }
        @Override public void mekTierLib$scrollTo(double x) {
            double local = x - leftPos - mekTierLib$getTrackLeft() - mekTierLib$getThumbWidth() / 2.0;
            int target = (int) Math.round(Math.max(0, Math.min(1, local / travel())) * (menu.lanes - menu.columns));
            mekTierLib$scrollBy(target - menu.firstLane());
        }
        @Override public void mekTierLib$scrollBy(int amount) {
            if (!menu.scrollTo(menu.firstLane() + amount)) return;
            int remaining = amount;
            while (remaining != 0) {
                // Vanilla sends a signed byte. Reserve all non-negative values for menu actions.
                int step = Math.max(-64, Math.min(64, remaining));
                send(step < 0 ? step - 64 : -step);
                remaining -= step;
            }
            int parts = menu.simulation ? 4 : 2;
            for (int i = 0; i < menu.lanes * parts; i++) {
                Slot slot = menu.slots.get(i);
                ((SlotPositionAccessor) slot).mekTierLib$setX(slot.isActive() ? menu.laneX(i / parts - menu.firstLane()) : -10_000);
            }
        }

        @Override protected void drawForegroundText(GuiGraphics graphics, int mouseX, int mouseY) {
            renderTitleText(graphics);
            if (menu.applied) {
                graphics.drawString(font, "ME", 14, 49, titleTextColor(), false);
                var state = text("status." + menu.status(0));
                drawTextScaledBound(graphics, state, 14, 62, titleTextColor(), 63);
            }
            graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, titleTextColor(), false);
            Component info = summary(true);
            graphics.drawString(font, info, imageWidth - font.width(info) - 7, inventoryLabelY, titleTextColor(), false);
            for (int col = 0; col < menu.columns; col++) {
                int lane = menu.firstLane() + col;
                int source = menu.modelSource(lane);
                if (source >= 0 && source != lane) {
                    drawTextScaledBound(graphics, Integer.toString(source + 1), menu.laneX(col) + 1, 20, 0x115B65, 14);
                }
                if (source == lane || menu.training(lane)) {
                    graphics.drawString(font, source == lane ? "S" : "T", menu.laneX(col) - 2, 58, 0x187334, false);
                }
            }
        }
    }
}
