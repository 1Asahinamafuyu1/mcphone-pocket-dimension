package com.pockettablet.client;

import com.pockettablet.data.TabletData;

public final class ClientTabletState {
    private static TabletData appData;

    private ClientTabletState() {}

    public static TabletData getAppData() {
        return appData;
    }

    public static void setAppData(TabletData value) {
        appData = value;
    }
}
