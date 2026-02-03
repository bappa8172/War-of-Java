#include "TextureAsset.h"
#include "AndroidOut.h"
#include <jni.h>
#include <vector>

// Helper to create a 1x1 pink texture to indicate missing assets
std::shared_ptr<TextureAsset> createFallbackTexture() {
    GLuint textureId;
    glGenTextures(1, &textureId);
    glBindTexture(GL_TEXTURE_2D, textureId);
    
    // Magenta (0xFF00FFFF) to make it obvious
    uint32_t pixel = 0xFF00FFFF; 
    
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, 1, 1, 0, GL_RGBA, GL_UNSIGNED_BYTE, &pixel);
    
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_REPEAT);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_REPEAT);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
    
    return std::shared_ptr<TextureAsset>(new TextureAsset(textureId));
}

std::shared_ptr<TextureAsset>
TextureAsset::loadAsset(android_app *app, const std::string &assetPath) {
    // 1. Get JNI Environment safely
    JNIEnv *env = nullptr;
    bool needsDetach = false;
    
    int getEnvStat = app->activity->vm->GetEnv((void**)&env, JNI_VERSION_1_6);
    if (getEnvStat == JNI_EDETACHED) {
        if (app->activity->vm->AttachCurrentThread(&env, nullptr) != 0) {
            aout << "Failed to attach current thread" << std::endl;
            return createFallbackTexture();
        }
        needsDetach = true;
    } else if (getEnvStat == JNI_EVERSION) {
        aout << "JNI Version not supported" << std::endl;
        return createFallbackTexture();
    }

    if (!env) {
        return createFallbackTexture();
    }

    // 2. Call loadTexture(String path)
    jobject activity = app->activity->javaGameActivity;
    jclass cls = env->GetObjectClass(activity);
    jmethodID mid = env->GetMethodID(cls, "loadTexture", "(Ljava/lang/String;)[I");
    if (!mid) {
        aout << "Failed to find loadTexture method" << std::endl;
        if (needsDetach) app->activity->vm->DetachCurrentThread();
        return createFallbackTexture();
    }

    jstring jPath = env->NewStringUTF(assetPath.c_str());
    jintArray result = (jintArray) env->CallObjectMethod(activity, mid, jPath);
    env->DeleteLocalRef(jPath);

    if (!result) {
        aout << "Failed to load texture from Java: " << assetPath << std::endl;
        if (needsDetach) app->activity->vm->DetachCurrentThread();
        return createFallbackTexture();
    }

    // 3. Process results
    jint *pixels = env->GetIntArrayElements(result, nullptr);
    if (!pixels) {
        aout << "Failed to get array elements" << std::endl;
        if (needsDetach) app->activity->vm->DetachCurrentThread();
        return createFallbackTexture();
    }

    int width = pixels[0];
    int height = pixels[1];
    
    int numPixels = width * height;
    std::vector<uint32_t> textureData(numPixels);
    
    for (int i = 0; i < numPixels; i++) {
        // Java returns ARGB_8888 (AARRGGBB)
        // OpenGL expects RGBA (RR GG BB AA)
        uint32_t argb = (uint32_t) pixels[i + 2];
        uint8_t a = (argb >> 24) & 0xFF;
        uint8_t r = (argb >> 16) & 0xFF;
        uint8_t g = (argb >> 8) & 0xFF;
        uint8_t b = (argb) & 0xFF;
        
        textureData[i] = (a << 24) | (b << 16) | (g << 8) | r;
    }

    env->ReleaseIntArrayElements(result, pixels, 0);
    if (needsDetach) app->activity->vm->DetachCurrentThread();

    // 4. Upload to OpenGL
    GLuint textureId;
    glGenTextures(1, &textureId);
    glBindTexture(GL_TEXTURE_2D, textureId);

    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);

    glTexImage2D(
            GL_TEXTURE_2D,
            0,
            GL_RGBA,
            width,
            height,
            0,
            GL_RGBA,
            GL_UNSIGNED_BYTE,
            textureData.data()
    );

    glGenerateMipmap(GL_TEXTURE_2D);

    return std::shared_ptr<TextureAsset>(new TextureAsset(textureId));
}

TextureAsset::~TextureAsset() {
    if (textureID_ != 0) {
        glDeleteTextures(1, &textureID_);
        textureID_ = 0;
    }
}
