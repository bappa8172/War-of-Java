#include "Utility.h"
#include "AndroidOut.h"

#include <GLES3/gl3.h>
#include <cmath>

#define CHECK_ERROR(e) case e: aout << "GL Error: "#e << std::endl; break;

bool Utility::checkAndLogGlError(bool alwaysLog) {
    GLenum error = glGetError();
    if (error == GL_NO_ERROR) {
        if (alwaysLog) {
            aout << "No GL error" << std::endl;
        }
        return true;
    } else {
        switch (error) {
            CHECK_ERROR(GL_INVALID_ENUM);
            CHECK_ERROR(GL_INVALID_VALUE);
            CHECK_ERROR(GL_INVALID_OPERATION);
            CHECK_ERROR(GL_INVALID_FRAMEBUFFER_OPERATION);
            CHECK_ERROR(GL_OUT_OF_MEMORY);
            default:
                aout << "Unknown GL error: " << error << std::endl;
        }
        return false;
    }
}

float *
Utility::buildOrthographicMatrix(float *outMatrix, float halfHeight, float aspect, float near,
                                 float far) {
    float halfWidth = halfHeight * aspect;

    // column 1
    outMatrix[0] = 1.f / halfWidth;
    outMatrix[1] = 0.f;
    outMatrix[2] = 0.f;
    outMatrix[3] = 0.f;

    // column 2
    outMatrix[4] = 0.f;
    outMatrix[5] = 1.f / halfHeight;
    outMatrix[6] = 0.f;
    outMatrix[7] = 0.f;

    // column 3
    outMatrix[8] = 0.f;
    outMatrix[9] = 0.f;
    outMatrix[10] = -2.f / (far - near);
    outMatrix[11] = -(far + near) / (far - near);

    // column 4
    outMatrix[12] = 0.f;
    outMatrix[13] = 0.f;
    outMatrix[14] = 0.f;
    outMatrix[15] = 1.f;

    return outMatrix;
}

float *Utility::buildIdentityMatrix(float *outMatrix) {
    // column 1
    outMatrix[0] = 1.f;
    outMatrix[1] = 0.f;
    outMatrix[2] = 0.f;
    outMatrix[3] = 0.f;

    // column 2
    outMatrix[4] = 0.f;
    outMatrix[5] = 1.f;
    outMatrix[6] = 0.f;
    outMatrix[7] = 0.f;

    // column 3
    outMatrix[8] = 0.f;
    outMatrix[9] = 0.f;
    outMatrix[10] = 1.f;
    outMatrix[11] = 0.f;

    // column 4
    outMatrix[12] = 0.f;
    outMatrix[13] = 0.f;
    outMatrix[14] = 0.f;
    outMatrix[15] = 1.f;

    return outMatrix;
}

float *Utility::buildPerspectiveMatrix(float *outMatrix, float fovY, float aspect,
                                        float nearZ, float farZ) {
    const float DEG2RAD = 3.14159265f / 180.0f;
    float tanHalfFovY = tanf(fovY * 0.5f * DEG2RAD);
    
    // Initialize to zero
    for (int i = 0; i < 16; i++) outMatrix[i] = 0.f;
    
    // column 1
    outMatrix[0] = 1.f / (aspect * tanHalfFovY);
    
    // column 2
    outMatrix[5] = 1.f / tanHalfFovY;
    
    // column 3
    outMatrix[10] = -(farZ + nearZ) / (farZ - nearZ);
    outMatrix[11] = -1.f;
    
    // column 4
    outMatrix[14] = -(2.f * farZ * nearZ) / (farZ - nearZ);
    
    return outMatrix;
}

float *Utility::buildLookAtMatrix(float *outMatrix,
                                   float eyeX, float eyeY, float eyeZ,
                                   float targetX, float targetY, float targetZ,
                                   float upX, float upY, float upZ) {
    // Calculate forward vector (from eye to target)
    float fX = targetX - eyeX;
    float fY = targetY - eyeY;
    float fZ = targetZ - eyeZ;
    
    // Normalize forward
    float fLen = sqrtf(fX*fX + fY*fY + fZ*fZ);
    if (fLen > 0.0001f) {
        fX /= fLen; fY /= fLen; fZ /= fLen;
    }
    
    // Calculate right vector (cross product of forward and up)
    float rX = fY * upZ - fZ * upY;
    float rY = fZ * upX - fX * upZ;
    float rZ = fX * upY - fY * upX;
    
    // Normalize right
    float rLen = sqrtf(rX*rX + rY*rY + rZ*rZ);
    if (rLen > 0.0001f) {
        rX /= rLen; rY /= rLen; rZ /= rLen;
    }
    
    // Recalculate up vector (cross product of right and forward)
    float uX = rY * fZ - rZ * fY;
    float uY = rZ * fX - rX * fZ;
    float uZ = rX * fY - rY * fX;
    
    // Build the view matrix (column-major order)
    // column 1
    outMatrix[0] = rX;
    outMatrix[1] = uX;
    outMatrix[2] = -fX;
    outMatrix[3] = 0.f;
    
    // column 2
    outMatrix[4] = rY;
    outMatrix[5] = uY;
    outMatrix[6] = -fY;
    outMatrix[7] = 0.f;
    
    // column 3
    outMatrix[8] = rZ;
    outMatrix[9] = uZ;
    outMatrix[10] = -fZ;
    outMatrix[11] = 0.f;
    
    // column 4 (translation)
    outMatrix[12] = -(rX * eyeX + rY * eyeY + rZ * eyeZ);
    outMatrix[13] = -(uX * eyeX + uY * eyeY + uZ * eyeZ);
    outMatrix[14] = (fX * eyeX + fY * eyeY + fZ * eyeZ);
    outMatrix[15] = 1.f;
    
    return outMatrix;
}