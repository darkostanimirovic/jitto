package com.sony.scalar.sysutil.didep;
public class Gpelibrary {
    public enum GS_FRAMEBUFFER_TYPE { ABGR8888, RGBA4444 }
    public static native void changeFrameBufferPixel(GS_FRAMEBUFFER_TYPE value);
}
