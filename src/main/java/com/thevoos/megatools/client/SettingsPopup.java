package com.thevoos.megatools.client;

import com.thevoos.megatools.Config;
import com.thevoos.megatools.menu.MenuStyle;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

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
    private static final int LABEL_COLOR = 0xFF404040;

    private final List<AbstractWidget> widgets = new ArrayList<>();
    private final MenuStyle openedWith;
    private final Runnable close;
    private @Nullable AbstractWidget focused;
    private DelaySlider delay;
    /** Hides the slider's tooltip after a click or scroll on it, until the mouse leaves it. */
    private boolean delayTooltipHidden;
    private final Tooltip delayTooltip = Tooltip.create(Component.translatable("gui.megatools.settings.delay.desc"));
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
    void layout(int screenW, int screenH, Font font)
    {
        widgets.clear();
        focused = null;

        w = Math.min(screenW - 20, WIDTH);
        h = TITLE_H + 6 * (BUTTON_H + ROW_GAP) + 2 + BUTTON_H + PAD;
        x = (screenW - w) / 2;
        y = Math.max(4, (screenH - h) / 2);
        int innerW = w - 2 * PAD;
        int cursor = y + TITLE_H;

        widgets.add(CycleButton.builder(MenuStyle::getTranslatedName, menuStyle)
                .withValues(MenuStyle.CLASSIC, MenuStyle.ICONS)
                .withTooltip(value -> Tooltip.create(Component.translatable("gui.megatools.settings.menu_style.desc")))
                .create(x + PAD, cursor, innerW, BUTTON_H, Component.translatable("gui.megatools.settings.menu_style"),
                        (button, value) -> menuStyle = value));
        cursor += BUTTON_H + ROW_GAP;

        widgets.add(CycleButton.builder(Config.MegaToolAnimation::getTranslatedName, animation)
                .withValues(Config.MegaToolAnimation.values())
                .withTooltip(value -> Tooltip.create(Component.translatable("gui.megatools.settings.animation.desc")))
                .create(x + PAD, cursor, innerW, BUTTON_H, Component.translatable("gui.megatools.settings.animation"),
                        (button, value) -> animation = value));
        cursor += BUTTON_H + ROW_GAP;

        delay = new DelaySlider(x + PAD, cursor, innerW, BUTTON_H);
        widgets.add(delay);
        cursor += BUTTON_H + ROW_GAP;

        widgets.add(CycleButton.builder(SettingsPopup::onOffName, oneHitHardBlocks)
                .withValues(true, false)
                .withTooltip(value -> Tooltip.create(Component.translatable("gui.megatools.settings.one_hit_hard_blocks.desc")))
                .create(x + PAD, cursor, innerW, BUTTON_H, Component.translatable("gui.megatools.settings.one_hit_hard_blocks"),
                        (button, value) -> oneHitHardBlocks = value));
        cursor += BUTTON_H + ROW_GAP;

        widgets.add(CycleButton.builder(SettingsPopup::onOffName, plateIndicator)
                .withValues(true, false)
                .withTooltip(value -> Tooltip.create(Component.translatable("gui.megatools.settings.plate_indicator.desc")))
                .create(x + PAD, cursor, innerW, BUTTON_H, Component.translatable("gui.megatools.settings.plate_indicator"),
                        (button, value) -> plateIndicator = value));
        cursor += BUTTON_H + ROW_GAP;

        widgets.add(CycleButton.builder(SettingsPopup::toolLookName, flatTextures)
                .withValues(false, true)
                .withTooltip(value -> Tooltip.create(Component.translatable("gui.megatools.settings.tool_models.desc")))
                .create(x + PAD, cursor, innerW, BUTTON_H, Component.translatable("gui.megatools.settings.tool_models"),
                        (button, value) -> flatTextures = value));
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

    void mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        for (AbstractWidget widget : widgets)
            if (widget.mouseClicked(event, doubleClick))
            {
                setFocused(widget);
                if (widget == delay)
                    delayTooltipHidden = true;
                return;
            }
        setFocused(null);
    }

    /** Passes the release to the clicked widget only, as vanilla screens do. */
    void mouseReleased(MouseButtonEvent event)
    {
        if (focused != null)
            focused.mouseReleased(event);
    }

    void mouseDragged(MouseButtonEvent event, double dx, double dy)
    {
        if (focused != null)
            focused.mouseDragged(event, dx, dy);
    }

    /** Scrolls the Delayed Break slider when the mouse is over it. */
    void mouseScrolled(double mouseX, double mouseY, double amount)
    {
        if (delay.isMouseOver(mouseX, mouseY) && delay.scroll(amount))
            delayTooltipHidden = true;
    }

    void keyPressed(KeyEvent event)
    {
        if (focused != null)
            focused.keyPressed(event);
    }

    private void setFocused(@Nullable AbstractWidget widget)
    {
        if (focused != null && focused != widget)
            focused.setFocused(false);
        focused = widget;
        if (widget != null)
            widget.setFocused(true);
    }

    void extract(GuiGraphicsExtractor graphics, Font font, int screenW, int screenH, int mouseX, int mouseY, float partialTick)
    {
        graphics.fill(0, 0, screenW, screenH, 0x90000000); // dims the menu behind
        ToolScreen.drawPanel(graphics, x, y, w, h);
        Component title = Component.translatable("gui.megatools.settings");
        graphics.text(font, title, x + (w - font.width(title)) / 2, y + 7, LABEL_COLOR, false);
        if (!delay.isMouseOver(mouseX, mouseY))
            delayTooltipHidden = false;
        delay.setTooltip(delayTooltipHidden ? null : delayTooltip);
        for (AbstractWidget widget : widgets)
            widget.extractRenderState(graphics, mouseX, mouseY, partialTick);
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
            AbstractWidget.playButtonClickSound(soundManager);
        }
    }
}
