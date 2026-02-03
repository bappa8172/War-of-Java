#include <jni.h>
#include <game-activity/native_app_glue/android_native_app_glue.h>
#include <game-activity/GameActivity.h>
#include "AndroidOut.h"
#include "Renderer.h"

// Global pointer for simple access
Renderer* g_Renderer = nullptr;

extern "C" {

JNIEXPORT void JNICALL
Java_m_mygame_test_MainActivity_nativeOnPuzzleSolved(JNIEnv *env, jobject thiz) {
    aout << "NATIVE: Puzzle Solved!" << std::endl;
}

JNIEXPORT void JNICALL
Java_m_mygame_test_MainActivity_nativeSetWorldColor(JNIEnv *env, jobject thiz, jfloat r, jfloat g, jfloat b) {
    if (g_Renderer) {
        g_Renderer->setWorldColor(r, g, b);
    }
}

JNIEXPORT void JNICALL
Java_m_mygame_test_MainActivity_nativeSetJoystickState(JNIEnv *env, jobject thiz, jfloat x, jfloat y) {
    if (g_Renderer) {
        g_Renderer->setJoystickInput(x, y);
    }
}

void handle_cmd(android_app *pApp, int32_t cmd) {
    switch (cmd) {
        case APP_CMD_INIT_WINDOW:
            pApp->userData = new Renderer(pApp);
            g_Renderer = (Renderer*)pApp->userData;
            break;
        case APP_CMD_TERM_WINDOW:
            if (pApp->userData) {
                auto *pRenderer = reinterpret_cast<Renderer *>(pApp->userData);
                pApp->userData = nullptr;
                delete pRenderer;
                g_Renderer = nullptr;
            }
            break;
        default:
            break;
    }
}

bool motion_event_filter_func(const GameActivityMotionEvent *motionEvent) {
    auto sourceClass = motionEvent->source & AINPUT_SOURCE_CLASS_MASK;
    return (sourceClass == AINPUT_SOURCE_CLASS_POINTER ||
            sourceClass == AINPUT_SOURCE_CLASS_JOYSTICK);
}

void android_main(struct android_app *pApp) {
    pApp->onAppCmd = handle_cmd;
    android_app_set_motion_event_filter(pApp, motion_event_filter_func);

    do {
        bool done = false;
        while (!done) {
            int timeout = 0;
            int events;
            android_poll_source *pSource;
            int result = ALooper_pollOnce(timeout, nullptr, &events,
                                          reinterpret_cast<void**>(&pSource));
            switch (result) {
                case ALOOPER_POLL_TIMEOUT:
                case ALOOPER_POLL_WAKE:
                    done = true;
                    break;
                case ALOOPER_EVENT_ERROR:
                    break;
                case ALOOPER_POLL_CALLBACK:
                    break;
                default:
                    if (pSource) {
                        pSource->process(pApp, pSource);
                    }
            }
        }

        if (pApp->userData) {
            auto *pRenderer = reinterpret_cast<Renderer *>(pApp->userData);
            pRenderer->handleInput();
            pRenderer->render();
        }
    } while (!pApp->destroyRequested);
}

}