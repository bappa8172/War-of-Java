#ifndef ANDROIDGLINVESTIGATIONS_RENDERER_H
#define ANDROIDGLINVESTIGATIONS_RENDERER_H

#include <EGL/egl.h>
#include <memory>
#include <vector>

#include "Model.h"
#include "Shader.h"

struct android_app;

struct PlayerState {
    float x, z;
    float rotY;
};

class Renderer {
public:
    inline Renderer(android_app *pApp) :
            app_(pApp),
            display_(EGL_NO_DISPLAY),
            surface_(EGL_NO_SURFACE),
            context_(EGL_NO_CONTEXT),
            width_(0),
            height_(0),
            rotation_(0.0f),
            gridColorR_(0.0f), gridColorG_(1.0f), gridColorB_(0.0f),
            joystickX_(0.0f), joystickY_(0.0f),
            shaderNeedsNewProjectionMatrix_(true) {
        player_.x = 0.0f;
        player_.z = 0.0f;
        player_.rotY = 0.0f;
        initRenderer();
    }

    virtual ~Renderer();
    void handleInput();
    void render();
    
    void setWorldColor(float r, float g, float b) {
        gridColorR_ = r; gridColorG_ = g; gridColorB_ = b;
    }
    
    void setJoystickInput(float x, float y) {
        joystickX_ = x;
        joystickY_ = y;
    }

private:
    void initRenderer();
    void updateRenderArea();
    void createModels();

    android_app *app_;
    EGLDisplay display_;
    EGLSurface surface_;
    EGLContext context_;
    EGLint width_;
    EGLint height_;
    
    float rotation_; 
    float gridColorR_, gridColorG_, gridColorB_;
    
    // Player Movement
    PlayerState player_;
    float joystickX_, joystickY_;

    bool shaderNeedsNewProjectionMatrix_;

    std::unique_ptr<Shader> shader_;
    std::vector<Model> models_;
};

#endif //ANDROIDGLINVESTIGATIONS_RENDERER_H