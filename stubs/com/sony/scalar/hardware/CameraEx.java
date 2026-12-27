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
    public native Camera.Parameters getSupportedParameters();
    public native int getPreviewMagnificationRatio(int level);
    public native void setPreviewMagnification(int level, Pair<Integer,Integer> center);
    public native void stopPreviewMagnification();
    public native void setPreviewMagnificationListener(PreviewMagnificationListener listener);
    public interface PreviewMagnificationListener {
        void onChanged(boolean active, int ratio, int level, Pair<Integer,Integer> center, CameraEx camera);
        void onInfoUpdated(boolean moving, Pair<Integer,Integer> center, CameraEx camera);
    }
    public native void incrementAperture();
    public native void decrementAperture();
    public native void incrementShutterSpeed();
    public native void decrementShutterSpeed();

    public static class AnalizedData { public com.sony.scalar.meta.Histogram hist; }
    public interface PreviewAnalizeListener { void onAnalizedData(AnalizedData data, CameraEx camera); }
    public native void setPreviewAnalizeListener(PreviewAnalizeListener listener);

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
        public native java.util.List<Integer> getSupportedPreviewMagnification();
        public native boolean isSupportedOVFPreviewMode();
        public native boolean getOVFPreviewMode();
        public native void setOVFPreviewMode(boolean value);
        public native String getDriveMode();
        public native String getMeteringMode();
        public native java.util.List<String> getSupportedMeteringModes();
        public native void setMeteringMode(String value);
        public native String getImageSize();
        public native String getPictureStorageFormat();
        public native String getImageAspectRatio();
        public native void setImageAspectRatio(String value);
        public native void setImageSize(String value);
        public native Pair<Integer, Integer> getShutterSpeed();
        public native int getAperture();
        public native int getISOSensitivity();
    }
}
