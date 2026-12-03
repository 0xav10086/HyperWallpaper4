package com.wallpaper4.module;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Rect;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam;

/**
 * PoC: make MiWallpaper's desktop/keyguard renderers use different images
 * on the inner and outer displays.
 *
 * Images live in /data/system/theme_magic/users/0/wallpaper/image/:
 *   wallpaper4_inner_home.jpg
 *   wallpaper4_inner_lock.jpg
 *   wallpaper4_outer_home.jpg
 *   wallpaper4_outer_lock.jpg
 */
public final class Wallpaper4Module extends XposedModule {
    private static final String TAG = "Wallpaper4";
    private static final String IMAGE_DIR =
            "/data/system/theme_magic/users/0/wallpaper/image/";

    @Override
    public void onPackageReady(PackageReadyParam param) {
        String packageName = param.getPackageName();
        log(Log.INFO, TAG, "onPackageReady: " + packageName);
        if (!"com.miui.miwallpaper".equals(packageName)) {
            return;
        }

        ClassLoader cl = param.getClassLoader();
        hookBitmap(cl, "com.miui.miwallpaper.container.openGL.DesktopAnimImageWallpaperRenderer",
                "home");
        hookBitmap(cl, "com.miui.miwallpaper.container.openGL.KeyguardAnimImageWallpaperRenderer",
                "lock");
    }

    private void hookBitmap(ClassLoader cl, String className, String kind) {
        try {
            Class<?> clazz = Class.forName(className, false, cl);
            Method method = clazz.getDeclaredMethod("getBitmap");
            hook(method).intercept(chain -> {
                try {
                    Object renderer = chain.getThisObject();
                    Context context = findContext(renderer);
                    if (context == null) {
                        log(Log.WARN, TAG, kind + ": context is null");
                        return chain.proceed();
                    }

                    int displayWidth = context.getResources().getDisplayMetrics().widthPixels;
                    int displayHeight = context.getResources().getDisplayMetrics().heightPixels;
                    Rect surface = findSurfaceSize(renderer);
                    int fold = -999;
                    try {
                        fold = Settings.Secure.getInt(context.getContentResolver(), "user_fold", -999);
                    } catch (Throwable ignored) {
                    }

                    int width = surface != null && surface.width() > 0
                            ? surface.width() : displayWidth;
                    boolean outer = width > 0 && width < 1500;
                    String fileName = "wallpaper4_" + (outer ? "outer_" : "inner_") + kind + ".jpg";
                    File file = new File(IMAGE_DIR, fileName);

                    log(Log.INFO, TAG, kind + ": display=" + displayWidth + "x" + displayHeight
                            + " surface=" + surface + " fold=" + fold
                            + " outer=" + outer + " file=" + file + " exists=" + file.exists());

                    Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath());
                    if (bitmap != null) {
                        log(Log.INFO, TAG, kind + ": using " + file.getName()
                                + " " + bitmap.getWidth() + "x" + bitmap.getHeight());
                        return bitmap;
                    }
                    log(Log.WARN, TAG, kind + ": decode failed, fallback to original");
                    return chain.proceed();
                } catch (Throwable t) {
                    log(Log.ERROR, TAG, kind + ": hook error", t);
                    return chain.proceed();
                }
            });
            log(Log.INFO, TAG, "hooked " + className + ".getBitmap");
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "hook failed: " + className, t);
        }
    }

    private static Context findContext(Object renderer) {
        Class<?> clazz = renderer.getClass();
        while (clazz != null) {
            try {
                Field field = clazz.getDeclaredField("mContext");
                field.setAccessible(true);
                Object value = field.get(renderer);
                if (value instanceof Context) {
                    return (Context) value;
                }
            } catch (Throwable ignored) {
            }
            clazz = clazz.getSuperclass();
        }
        return null;
    }

    private static Rect findSurfaceSize(Object renderer) {
        Class<?> clazz = renderer.getClass();
        while (clazz != null) {
            try {
                Field field = clazz.getDeclaredField("mSurfaceSize");
                field.setAccessible(true);
                Object value = field.get(renderer);
                if (value instanceof Rect) {
                    return new Rect((Rect) value);
                }
            } catch (Throwable ignored) {
            }
            clazz = clazz.getSuperclass();
        }
        return null;
    }
}
