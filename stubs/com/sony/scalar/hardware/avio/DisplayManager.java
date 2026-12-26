package com.sony.scalar.hardware.avio;

public class DisplayManager {
    public interface DisplayEventListener { void onDeviceStatusChanged(int event); }
    public class DeviceInfo { public int aspect; }
    public native DeviceInfo getDeviceInfo(String id);
    public native String getActiveDevice();
    public native void setDisplayStatusListener(DisplayEventListener listener);
    public native void releaseDisplayStatusListener();
    public native void finish();
}
