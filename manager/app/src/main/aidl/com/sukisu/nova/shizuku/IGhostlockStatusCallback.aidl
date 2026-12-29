package com.sukisu.nova.shizuku;

oneway interface IGhostlockStatusCallback {
    void onStatus(String step, String status) = 1;
}
