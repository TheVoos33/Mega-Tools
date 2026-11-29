package com.thevoos.megatools.menu;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;

import java.util.function.Consumer;

/** A {@code SimpleContainer} that reports every change to one listener; 26.1 removed its own listeners. */
public class ListenedContainer extends SimpleContainer
{
    private Consumer<Container> listener = container -> {};

    public ListenedContainer(int size)
    {
        super(size);
    }

    /** Sets the listener; set it after filling the container so loading doesn't trigger a write. */
    public void setListener(Consumer<Container> listener)
    {
        this.listener = listener;
    }

    @Override
    public void setChanged()
    {
        super.setChanged();
        listener.accept(this);
    }
}
