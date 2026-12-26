package com.sony.scalar.hardware;

import android.hardware.Camera;
import android.util.Pair;

// Compile-only declarations. The camera supplies every implementation.
public class CameraEx {
    public static class OpenOptions {}
    public static native CameraEx open(int id, OpenOptions options);
    public native Camera getNormalCamera();
    public native void release();
    public native void cancelTakePicture();
    public native void incrementAperture();
    public native void decrementAperture();
    public native void incrementShutterSpeed();
    public native void decrementShutterSpeed();

    public static class StoreImageInfo { public String DirectoryName, FileName; }
    public interface StoreImageCompleteListener { void onDone(int id, StoreImageInfo info, CameraEx ex); }
    public native void setStoreImageCompleteListener(StoreImageCompleteListener listener);
    public static class AutoPictureReviewControl {
        public native void setPictureReviewTime(int time);
        public native int getPictureReviewTime();
    }
    public native void setAutoPictureReviewControl(AutoPictureReviewControl control);
    public native ParametersModifier createParametersModifier(Camera.Parameters p);
    public static class ParametersModifier {
        public native String getDriveMode();
        public native String getImageSize();
        public native String getPictureStorageFormat();
        public native String getImageAspectRatio();
        public native Pair<Integer, Integer> getShutterSpeed();
        public native int getAperture();
        public native int getISOSensitivity();
    }
}
