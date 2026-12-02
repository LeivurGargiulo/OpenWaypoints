package dev.leivur.openwaypoints.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/** Minimal "type a name" dialog. */
public class TextPromptScreen extends Screen {
    private final Screen parent;
    private final String initial;
    private final Consumer<String> onDone;
    private EditBox box;

    public TextPromptScreen(Screen parent, String title, String initial, Consumer<String> onDone) {
        super(Component.literal(title));
        this.parent = parent;
        this.initial = initial;
        this.onDone = onDone;
    }

    @Override
    protected void init() {
        this.box = new EditBox(this.font, this.width / 2 - 100, this.height / 2 - 10, 200, 20, this.title);
        this.box.setMaxLength(32);
        this.box.setValue(this.initial);
        this.addRenderableWidget(this.box);
        this.setInitialFocus(this.box);
        this.addRenderableWidget(Button.builder(Component.literal("OK"), b -> {
            String value = this.box.getValue().trim();
            if (!value.isEmpty()) this.onDone.accept(value);
            this.minecraft.setScreenAndShow(this.parent);
        }).bounds(this.width / 2 - 100, this.height / 2 + 20, 98, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> this.minecraft.setScreenAndShow(this.parent))
                .bounds(this.width / 2 + 2, this.height / 2 + 20, 98, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(this.font, this.title, this.width / 2, this.height / 2 - 28, 0xFFFFFFFF);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreenAndShow(this.parent);
    }
}
