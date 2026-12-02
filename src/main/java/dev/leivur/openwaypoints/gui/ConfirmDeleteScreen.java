package dev.leivur.openwaypoints.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** "Are you sure?" dialog. Returns to the parent screen either way. */
public class ConfirmDeleteScreen extends Screen {
    private final Screen parent;
    private final String message;
    private final Runnable onConfirm;

    public ConfirmDeleteScreen(Screen parent, String message, Runnable onConfirm) {
        super(Component.literal("Confirm"));
        this.parent = parent;
        this.message = message;
        this.onConfirm = onConfirm;
    }

    @Override
    protected void init() {
        this.addRenderableWidget(Button.builder(Component.literal("Delete"), b -> {
            this.onConfirm.run();
            this.minecraft.setScreenAndShow(this.parent);
        }).bounds(this.width / 2 - 102, this.height / 2 + 8, 100, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> onClose())
                .bounds(this.width / 2 + 2, this.height / 2 + 8, 100, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(this.font, this.message, this.width / 2, this.height / 2 - 18, 0xFFFFFFFF);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreenAndShow(this.parent);
    }
}
