#include "Renderer.h"

#include <game-activity/native_app_glue/android_native_app_glue.h>
#include <GLES3/gl3.h>
#include <memory>
#include <vector>
#include <jni.h>
#include <cmath>

#include "AndroidOut.h"
#include "Shader.h"
#include "Utility.h"
#include "TextureAsset.h"

#define CYBER_BLACK 0.05f, 0.07f, 0.1f, 1.0f 

static const char *vertex = R"vertex(#version 300 es
in vec3 inPosition;
in vec2 inUV;

out vec2 fragUV;
out vec3 fragPos;

uniform mat4 uProjection;
uniform mat4 uModel;
uniform mat4 uView; // NEW: View Matrix

void main() {
    fragUV = inUV;
    fragPos = inPosition;
    // P * V * M
    gl_Position = uProjection * uView * uModel * vec4(inPosition, 1.0);
}
)vertex";

static const char *fragment = R"fragment(#version 300 es
precision mediump float;

in vec2 fragUV;
in vec3 fragPos;

uniform sampler2D uTexture;
uniform int uUseTexture;
uniform vec4 uColor;

out vec4 outColor;

void main() {
    if (uUseTexture == 1) {
        outColor = texture(uTexture, fragUV);
        outColor.rgb += 0.2; 
    } else {
        float dist = length(fragPos.xz);
        float alpha = 1.0 - smoothstep(10.0, 30.0, dist); // Increased draw distance
        outColor = uColor * alpha;
    }
}
)fragment";

Renderer::~Renderer() {
    if (display_ != EGL_NO_DISPLAY) {
        eglMakeCurrent(display_, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
        if (context_ != EGL_NO_CONTEXT) eglDestroyContext(display_, context_);
        if (surface_ != EGL_NO_SURFACE) eglDestroySurface(display_, surface_);
        eglTerminate(display_);
        display_ = EGL_NO_DISPLAY;
    }
}

void Renderer::render() {
    updateRenderArea();

    glClearColor(CYBER_BLACK);
    glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);

    glEnable(GL_DEPTH_TEST);

    // --- PHYSICS / MOVEMENT ---
    float speed = 0.1f;
    
    // In OpenGL:
    // +Z is towards camera
    // -Z is into screen
    // +X is right
    // -X is left
    
    // Joystick Y (Up) is negative in screen coords usually, but let's assume -1.0 is forward
    // If joystickY is negative (pushed up), we want to move -Z (forward)
    player_.z += joystickY_ * speed;
    player_.x += joystickX_ * speed;

    rotation_ += 0.02f;

    shader_->activate();
    
    // --- CAMERA (VIEW MATRIX) ---
    // Camera follows player but looks slightly down
    float camHeight = 3.0f;
    float camDist = 4.0f;
    
    // Position: Behind and Above player
    float camX = player_.x;
    float camY = camHeight;
    float camZ = player_.z + camDist;
    
    // Target: Player Position
    float targetX = player_.x;
    float targetY = 0.0f;
    float targetZ = player_.z; // Look forward

    float viewMatrix[16];
    Utility::buildLookAtMatrix(viewMatrix, 
        camX, camY, camZ, 
        targetX, targetY, targetZ, 
        0.0f, 1.0f, 0.0f);
        
    // We need to implement setViewMatrix in Shader or just pass it to shader
    // For now, let's assume we added a uView uniform.
    GLint viewLoc = glGetUniformLocation(shader_->getProgram(), "uView");
    if(viewLoc != -1) glUniformMatrix4fv(viewLoc, 1, false, viewMatrix);

    if (shaderNeedsNewProjectionMatrix_) {
        float projectionMatrix[16] = {0};
        float aspect = float(width_) / height_;
        // Use Perspective Projection for 3D world
        Utility::buildPerspectiveMatrix(projectionMatrix, 60.0f, aspect, 0.1f, 100.0f);
        shader_->setProjectionMatrix(projectionMatrix);
        shaderNeedsNewProjectionMatrix_ = false;
    }
    
    // --- GRID ---
    float gridMatrix[16];
    Utility::buildIdentityMatrix(gridMatrix);
    // Grid stays at 0,0? No, infinite grid illusion? 
    // Let's just draw the grid centered at the player snapped to units
    // or just large grid.
    
    shader_->setUseTexture(0);
    shader_->setColor(gridColorR_, gridColorG_, gridColorB_, 1.0f); 
    shader_->setModelMatrix(gridMatrix);
    
    if (!models_.empty()) {
        shader_->drawModel(models_[0]);
    }

    // --- CUBE (Target) ---
    // Let's place the cube at (0, 0, -5) fixed world position
    float cubeX = 0.0f;
    float cubeZ = -5.0f;

    float cubeMatrix[16];
    Utility::buildIdentityMatrix(cubeMatrix);
    
    // Translate
    cubeMatrix[12] = cubeX;
    cubeMatrix[13] = 0.5f + sin(rotation_ * 2.0f) * 0.2f; // Bob height
    cubeMatrix[14] = cubeZ;
    
    // Rotate
    // (Simplified, overwrite rotation part)
    float cosR = cos(rotation_);
    float sinR = sin(rotation_);
    cubeMatrix[0] = cosR;  cubeMatrix[2] = sinR;
    cubeMatrix[8] = -sinR; cubeMatrix[10] = cosR;
    
    shader_->setUseTexture(1);
    shader_->setModelMatrix(cubeMatrix);
    
    if (models_.size() > 1) {
        shader_->drawModel(models_[1]);
    }
    
    // --- COLLISION CHECK ---
    float dx = player_.x - cubeX;
    float dz = player_.z - cubeZ;
    float dist = sqrt(dx*dx + dz*dz);
    
    // If close (distance < 1.5 units), tell Java to show "HACK" button
    // We need a JNI call for this. But calling JNI every frame is expensive.
    // Optimization: Only call if state changes.
    static bool wasInRange = false;
    bool inRange = (dist < 2.0f);
    
    if (inRange != wasInRange) {
        wasInRange = inRange;
        JNIEnv* env = nullptr;
        if (app_->activity->vm->AttachCurrentThread(&env, nullptr) == JNI_OK) {
             jobject activity = app_->activity->javaGameActivity;
             jclass cls = env->GetObjectClass(activity);
             jmethodID mid = env->GetMethodID(cls, "showHackButton", "(Z)V");
             if (mid) env->CallVoidMethod(activity, mid, inRange);
             app_->activity->vm->DetachCurrentThread();
        }
    }

    auto swapResult = eglSwapBuffers(display_, surface_);
    assert(swapResult == EGL_TRUE);
}

// ... (Rest of Init, CreateModels same as Phase 2)
// NOTE: We need to update createModels to make a BIGGER grid for exploration
void Renderer::createModels() {
    models_.clear();

    std::vector<Vertex> gridVertices;
    std::vector<Index> gridIndices;
    
    int gridSize = 40; // Bigger grid
    float step = 1.0f;
    float y = 0.0f;
    Index idx = 0;

    for(int i = -gridSize; i <= gridSize; i++) {
        gridVertices.push_back(Vertex(Vector3{float(i)*step, y, -gridSize*step}, Vector2{0,0}));
        gridVertices.push_back(Vertex(Vector3{float(i)*step, y, gridSize*step}, Vector2{0,0}));
        gridIndices.push_back(idx++);
        gridIndices.push_back(idx++);

        gridVertices.push_back(Vertex(Vector3{-gridSize*step, y, float(i)*step}, Vector2{0,0}));
        gridVertices.push_back(Vertex(Vector3{gridSize*step, y, float(i)*step}, Vector2{0,0}));
        gridIndices.push_back(idx++);
        gridIndices.push_back(idx++);
    }
    
    auto dummyTex = TextureAsset::loadAsset(app_, "android_robot.png"); 
    models_.emplace_back(gridVertices, gridIndices, dummyTex, GL_LINES);

    // Cube Logic Same
    std::vector<Vertex> cubeVertices = {
        Vertex(Vector3{-0.5f, -0.5f,  0.5f}, Vector2{0, 1}),
        Vertex(Vector3{ 0.5f, -0.5f,  0.5f}, Vector2{1, 1}),
        Vertex(Vector3{ 0.5f,  0.5f,  0.5f}, Vector2{1, 0}),
        Vertex(Vector3{-0.5f,  0.5f,  0.5f}, Vector2{0, 0}),
        Vertex(Vector3{-0.5f, -0.5f, -0.5f}, Vector2{1, 1}),
        Vertex(Vector3{ 0.5f, -0.5f, -0.5f}, Vector2{0, 1}),
        Vertex(Vector3{ 0.5f,  0.5f, -0.5f}, Vector2{0, 0}),
        Vertex(Vector3{-0.5f,  0.5f, -0.5f}, Vector2{1, 0}),
    };
    
    std::vector<Index> cubeIndices = {
        0, 1, 2, 2, 3, 0,
        1, 5, 6, 6, 2, 1,
        5, 4, 7, 7, 6, 5,
        4, 0, 3, 3, 7, 4,
        3, 2, 6, 6, 7, 3,
        4, 5, 1, 1, 0, 4
    };

    models_.emplace_back(cubeVertices, cubeIndices, dummyTex, GL_TRIANGLES);
}

// REMOVED TriggerPuzzle from Touch Input
void Renderer::handleInput() {
    auto *inputBuffer = android_app_swap_input_buffers(app_);
    if (!inputBuffer) return;
    android_app_clear_motion_events(inputBuffer);
    android_app_clear_key_events(inputBuffer);
}

void Renderer::initRenderer() {
    // ... (EGL Setup) ...
    constexpr EGLint attribs[] = {
            EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
            EGL_SURFACE_TYPE, EGL_WINDOW_BIT,
            EGL_BLUE_SIZE, 8, EGL_GREEN_SIZE, 8, EGL_RED_SIZE, 8,
            EGL_DEPTH_SIZE, 24,
            EGL_NONE
    };

    auto display = eglGetDisplay(EGL_DEFAULT_DISPLAY);
    eglInitialize(display, nullptr, nullptr);

    EGLint numConfigs;
    eglChooseConfig(display, attribs, nullptr, 0, &numConfigs);

    std::unique_ptr<EGLConfig[]> supportedConfigs(new EGLConfig[numConfigs]);
    eglChooseConfig(display, attribs, supportedConfigs.get(), numConfigs, &numConfigs);

    auto config = *std::find_if(
            supportedConfigs.get(),
            supportedConfigs.get() + numConfigs,
            [&display](const EGLConfig &config) {
                EGLint red, green, blue, depth;
                if (eglGetConfigAttrib(display, config, EGL_RED_SIZE, &red)
                    && eglGetConfigAttrib(display, config, EGL_GREEN_SIZE, &green)
                    && eglGetConfigAttrib(display, config, EGL_BLUE_SIZE, &blue)
                    && eglGetConfigAttrib(display, config, EGL_DEPTH_SIZE, &depth)) {
                    return red == 8 && green == 8 && blue == 8 && depth == 24;
                }
                return false;
            });

    EGLint format;
    eglGetConfigAttrib(display, config, EGL_NATIVE_VISUAL_ID, &format);
    EGLSurface surface = eglCreateWindowSurface(display, config, app_->window, nullptr);
    EGLint contextAttribs[] = {EGL_CONTEXT_CLIENT_VERSION, 3, EGL_NONE};
    EGLContext context = eglCreateContext(display, config, nullptr, contextAttribs);
    eglMakeCurrent(display, surface, surface, context);

    display_ = display;
    surface_ = surface;
    context_ = context;
    width_ = -1;
    height_ = -1;
    rotation_ = 0.0f;

    // Load shader
    shader_ = std::unique_ptr<Shader>(
            Shader::loadShader(vertex, fragment, "inPosition", "inUV", "uProjection"));
    shader_->activate();
    
    glEnable(GL_BLEND);
    glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
    
    createModels();
}

void Renderer::updateRenderArea() {
    EGLint width;
    eglQuerySurface(display_, surface_, EGL_WIDTH, &width);
    EGLint height;
    eglQuerySurface(display_, surface_, EGL_HEIGHT, &height);

    if (width != width_ || height != height_) {
        width_ = width;
        height_ = height;
        glViewport(0, 0, width, height);
        shaderNeedsNewProjectionMatrix_ = true;
    }
}
