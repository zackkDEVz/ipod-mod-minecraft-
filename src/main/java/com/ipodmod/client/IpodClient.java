package com.ipodmod.client;

import net.minecraft.client.Minecraft;

public final class IpodClient {
    private IpodClient() {}

    public static void open() {
        Minecraft.getInstance().setScreen(new IpodScreen());
    }
}
