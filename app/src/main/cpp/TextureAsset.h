#ifndef ANDROIDGLINVESTIGATIONS_TEXTUREASSET_H
#define ANDROIDGLINVESTIGATIONS_TEXTUREASSET_H

#include <memory>
#include <game-activity/native_app_glue/android_native_app_glue.h>
#include <GLES3/gl3.h>
#include <string>
#include <vector>

class TextureAsset {
public:
    /*!
     * Loads a texture asset from the assets/ directory using JNI
     * @param app The android app instance to access JNI
     * @param assetPath The path to the asset
     * @return a shared pointer to a texture asset
     */
    static std::shared_ptr<TextureAsset>
    loadAsset(android_app *app, const std::string &assetPath);

    ~TextureAsset();

    /*!
     * @return the texture id for use with OpenGL
     */
    constexpr GLuint getTextureID() const { return textureID_; }

    // Constructor made public to allow helper functions to create instances
    inline TextureAsset(GLuint textureId) : textureID_(textureId) {}

private:
    GLuint textureID_;
};

#endif //ANDROIDGLINVESTIGATIONS_TEXTUREASSET_H
