package com.thevoos.megatools.client;

import com.thevoos.megatools.Config;
import com.thevoos.megatools.menu.MenuStyle;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Settings popup of the tool menu: menu style, Mega Tool animation, Delayed Break delay, one-hit hard
 * blocks, plate indicator and tool look (the flat textures resource pack). Changes are only saved by Done; Esc or a click outside
 * discards them. Drawn by {@code ToolScreen}, which forwards input while it is open.
 */
final class SettingsPopup
{
    private static final int PAD = 8;
    private static final int WIDTH = 240;
    private static final int BUTTON_H = 20;
    private static final int ROW_GAP = 4;
    private static final int TITLE_H = 20;
    private static final int LABEL_COLOR = 0x404040;
    /** Z offset above the tool menu and its item counts and durability bars, which are drawn at 300. */
    private static final float DEPTH = 400.0F;

    private final List<AbstractWidget> widgets = new ArrayList<>();
    /** Tooltip text per widget. */
    private final Map<AbstractWidget, Component> tooltips = new IdentityHashMap<>();
    private final MenuStyle openedWith;
    private final Runnable close;
    private @Nullable AbstractWidget focused;
    private DelaySlider delay;
    /** Hides the slider's tooltip after a click or scroll on it, until the mouse leaves it. */
    private boolean delayTooltipHidden;
    /** Shown as Classic while the config says ASK. */
    private final MenuStyle initialMenuStyle = Config.MENU_STYLE.get() == MenuStyle.ICONS ? MenuStyle.ICONS : MenuStyle.CLASSIC;
    private MenuStyle menuStyle = initialMenuStyle;
    private Config.MegaToolAnimation animation = Config.MEGA_TOOL_ANIMATION.get();
    private int delayTicks = Config.MEGA_TOOL_HOLD_DELAY_TICKS.get();
    private boolean oneHitHardBlocks = Config.MEGA_TOOL_ONE_HIT_HARD_BLOCKS.get();
    private boolean plateIndicator = Config.PLATE_INDICATOR.get();
    private boolean flatTextures = FlatTextures.isOn();

    private int x, y, w, h;

    /**
     * @param openedWith the style of the open tool menu
     * @param close      closes the popup
     */
    SettingsPopup(MenuStyle openedWith, Runnable close)
    {
        this.openedWith = openedWith;
        this.close = close;
    }

    /** Returns whether the menu style changed, which requires reopening the menu. */
    boolean menuStyleChanged()
    {
        return Config.MENU_STYLE.get() != MenuStyle.ASK && Config.MENU_STYLE.get() != openedWith;
    }

    /** Builds the widgets for this screen size. */
    void layout(int screenW, int screenH)
    {
        widgets.clear();
        tooltips.clear();
        focused = null;

        w = Math.min(screenW - 20, WIDTH);
        h = TITLE_H + 6 * (BUTTON_H + ROW_GAP) + 2 + BUTTON_H + PAD;
        x = (screenW - w) / 2;
        y = Math.max(4, (screenH - h) / 2);
        int innerW = w - 2 * PAD;
        int cursor = y + TITLE_H;

        add(CycleButton.builder(MenuStyle::getTranslatedName)
                .withValues(MenuStyle.CLASSIC, MenuStyle.ICONS)
                .withInitialValue(menuStyle)
                .create(x + PAD, cursor, innerW, BUTTON_H, Component.translatable("gui.megatools.settings.menu_style"),
                        (button, value) -> menuStyle = value), "gui.megatools.settings.menu_style.desc");
        cursor += BUTTON_H + ROW_GAP;

        add(CycleButton.builder(Config.MegaToolAnimation::getTranslatedName)
                .withValues(Config.MegaToolAnimation.values())
                .withInitialValue(animation)
                .create(x + PAD, cursor, innerW, BUTTON_H, Component.translatable("gui.megatools.settings.animation"),
                        (button, value) -> animation = value), "gui.megatools.settings.animation.desc");
        cursor += BUTTON_H + ROW_GAP;

        delay = new DelaySlider(x + PAD, cursor, innerW, BUTTON_H);
        add(delay, "gui.megatools.settings.delay.desc");
        cursor += BUTTON_H + ROW_GAP;

        add(CycleButton.builder(SettingsPopup::onOffName)
                .withValues(true, false)
                .withInitialValue(oneHitHardBlocks)
                .create(x + PAD, cursor, innerW, BUTTON_H, Component.translatable("gui.megatools.settings.one_hit_hard_blocks"),
                        (button, value) -> oneHitHardBlocks = value), "gui.megatools.settings.one_hit_hard_blocks.desc");
        cursor += BUTTON_H + ROW_GAP;

        add(CycleButton.builder(SettingsPopup::onOffName)
                .withValues(true, false)
                .withInitialValue(plateIndicator)
                .create(x + PAD, cursor, innerW, BUTTON_H, Component.translatable("gui.megatools.settings.plate_indicator"),
                        (button, value) -> plateIndicator = value), "gui.megatools.settings.plate_indicator.desc");
        cursor += BUTTON_H + ROW_GAP;

        add(CycleButton.builder(SettingsPopup::toolLookName)
                .withValues(false, true)
                .withInitialValue(flatTextures)
                .create(x + PAD, cursor, innerW, BUTTON_H, Component.translatable("gui.megatools.settings.tool_models"),
                        (button, value) -> flatTextures = value), "gui.megatools.settings.tool_models.desc");
        cursor += BUTTON_H + ROW_GAP + 2;

        int doneW = Math.min(innerW, 100);
        widgets.add(Button.builder(Component.translatable("gui.done"), b ->
                {
                    apply();
                    close.run();
                })
                .bounds(x + (w - doneW) / 2, cursor, doneW, BUTTON_H)
                .build());
    }

    private void add(AbstractWidget widget, String tooltipKey)
    {
        widgets.add(widget);
        tooltips.put(widget, Component.translatable(tooltipKey));
    }

    private static Component onOffName(boolean on)
    {
        return Component.translatable(on ? "options.on" : "options.off");
    }

    private static Component toolLookName(boolean flat)
    {
        return Component.translatable(flat ? "gui.megatools.settings.flat" : "gui.megatools.settings.models_3d");
    }

    /** Saves the changed settings. The resource pack is switched last because it reloads resources. */
    private void apply()
    {
        if (menuStyle != initialMenuStyle)
        {
            Config.MENU_STYLE.set(menuStyle);
            Config.MENU_STYLE.save();
        }
        if (animation != Config.MEGA_TOOL_ANIMATION.get())
        {
            Config.MEGA_TOOL_ANIMATION.set(animation);
            Config.MEGA_TOOL_ANIMATION.save();
        }
        if (delayTicks != Config.MEGA_TOOL_HOLD_DELAY_TICKS.get())
        {
            Config.MEGA_TOOL_HOLD_DELAY_TICKS.set(delayTicks);
            Config.MEGA_TOOL_HOLD_DELAY_TICKS.save();
        }
        if (oneHitHardBlocks != Config.MEGA_TOOL_ONE_HIT_HARD_BLOCKS.get())
        {
            Config.MEGA_TOOL_ONE_HIT_HARD_BLOCKS.set(oneHitHardBlocks);
            Config.MEGA_TOOL_ONE_HIT_HARD_BLOCKS.save();
        }
        if (plateIndicator != Config.PLATE_INDICATOR.get())
        {
            Config.PLATE_INDICATOR.set(plateIndicator);
            Config.PLATE_INDICATOR.save();
        }
        if (flatTextures != FlatTextures.isOn())
            FlatTextures.setOn(flatTextures);
    }

    boolean isInside(double mouseX, double mouseY)
    {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    void mouseClicked(double mouseX, double mouseY, int button)
    {
        for (AbstractWidget widget : widgets)
            if (widget.mouseClicked(mouseX, mouseY, button))
            {
                setFocused(widget);
                if (widget == delay)
                    delayTooltipHidden = true;
                return;
            }
        setFocused(null);
    }

    /** Passes the release to the clicked widget only, as vanilla screens do. */
    void mouseReleased(double mouseX, double mouseY, int button)
    {
        if (focused != null)
            focused.mouseReleased(mouseX, mouseY, button);
    }

    void mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY)
    {
        if (focused != null)
            focused.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    /** Scrolls the Delayed Break slider when the mouse is over it. */
    void mouseScrolled(double mouseX, double mouseY, double amount)
    {
        if (delay.isMouseOver(mouseX, mouseY) && delay.scroll(amount))
            delayTooltipHidden = true;
    }

    void keyPressed(int keyCode, int scanCode, int modifiers)
    {
        if (focused != null)
            focused.keyPressed(keyCode, scanCode, modifiers);
    }

    private void setFocused(@Nullable AbstractWidget widget)
    {
        if (focused != null && focused != widget)
            focused.setFocused(false);
        focused = widget;
        if (widget != null)
            widget.setFocused(true);
    }

    void render(GuiGraphics graphics, Font font, int screenW, int screenH, int mouseX, int mouseY, float partialTick)
    {
        graphics.flush(); // durability bars ignore depth, so draw them before the popup
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, DEPTH);
        graphics.fill(0, 0, screenW, screenH, 0x90000000); // dims the menu behind
        ToolScreen.drawPanel(graphics, x, y, w, h);
        Component title = Component.translatable("gui.megatools.settings");
        graphics.drawString(font, title, x + (w - font.width(title)) / 2, y + 7, LABEL_COLOR, false);

        for (AbstractWidget widget : widgets)
            widget.render(graphics, mouseX, mouseY, partialTick);

        if (!delay.isMouseOver(mouseX, mouseY))
            delayTooltipHidden = false;
        // tooltip of the widget under the mouse
        for (AbstractWidget widget : widgets)
            if (widget.isMouseOver(mouseX, mouseY) && tooltips.containsKey(widget) && !(widget == delay && delayTooltipHidden))
                graphics.renderTooltip(font, font.split(tooltips.get(widget), 200), mouseX, mouseY);
        graphics.pose().popPose();
    }

    private static final int DELAY_MIN = Config.HOLD_DELAY_MIN;
    private static final int DELAY_MAX = Config.HOLD_DELAY_MAX;

    /** Slider for the Delayed Break delay. */
    private final class DelaySlider extends AbstractSliderButton
    {
        private static final int MIN = DELAY_MIN;
        private static final int MAX = DELAY_MAX;

        DelaySlider(int x, int y, int width, int height)
        {
            super(x, y, width, height, Component.empty(), (delayTicks - MIN) / (double) (MAX - MIN));
            updateMessage();
        }

        private int ticks()
        {
            return MIN + (int) Math.round(value * (MAX - MIN));
        }

        @Override
        protected void updateMessage()
        {
            int ticks = ticks();
            setMessage(Component.translatable("gui.megatools.settings.delay", ticks, String.format("%.2f", ticks / 20.0)));
        }

        @Override
        protected void applyValue()
        {
            delayTicks = ticks();
        }

        /** Moves the delay one tick per scroll step; returns whether it scrolled. */
        boolean scroll(double amount)
        {
            if (amount == 0)
                return false;
            int ticks = Mth.clamp(ticks() + (amount > 0 ? 1 : -1), MIN, MAX);
            value = (ticks - MIN) / (double) (MAX - MIN);
            applyValue();
            updateMessage();
            return true;
        }

        /** Plays the click on press too; vanilla sliders only click on release. */
        @Override
        public void playDownSound(SoundManager soundManager)
        {
            soundManager.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}
