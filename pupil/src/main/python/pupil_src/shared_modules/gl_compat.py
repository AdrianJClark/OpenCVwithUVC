import logging
from OpenGL.GLES2 import *

logger = logging.getLogger(__name__)

# ---------------------------------------------------------------------------
# 1. Legacy Desktop OpenGL Constants Removed in OpenGL ES 2.0
# ---------------------------------------------------------------------------
# Line & Polygon Smoothing (removed in OpenGL ES)
GL_LINE_SMOOTH = 0x0B20
GL_POLYGON_SMOOTH = 0x0B41
GL_LINE_SMOOTH_HINT = 0x0C52
GL_POLYGON_SMOOTH_HINT = 0x0C53
GL_POINT_SMOOTH = 0x0B10
GL_POINT_SMOOTH_HINT = 0x0C51
GL_PERSPECTIVE_CORRECTION_HINT = 0x0C50
GL_MULTISAMPLE = 0x809D

# Hint modes
GL_DONT_CARE = 0x1100
GL_FASTEST = 0x1101
GL_NICEST = 0x1102
# Matrix modes (fixed-function pipeline)
GL_MODELVIEW = 0x1700
GL_PROJECTION = 0x1701
GL_TEXTURE = 0x1702

# Point sprites & shaders (always enabled or handled via shaders in GLES2)
GL_POINT_SPRITE = 0x8861
GL_COORD_REPLACE = 0x8862
GL_VERTEX_PROGRAM_POINT_SIZE = 0x8642
GL_PROGRAM_POINT_SIZE = 0x8642

# Polygon modes (GLES2 only supports GL_FILL)
GL_POINT = 0x1B00
GL_LINE = 0x1B01
GL_FILL = 0x1B02

# Legacy texture & lighting enums
GL_CLAMP = 0x2900
GL_TEXTURE_1D = 0x0DE0
GL_LIGHTING = 0x0B50
GL_SMOOTH = 0x1D01
GL_FLAT = 0x1D00
GL_QUADS = 0x0007

# ---------------------------------------------------------------------------
# 2. Safe Wrappers for glEnable / glDisable
# ---------------------------------------------------------------------------
# Calling glEnable with desktop-only enums causes GL_INVALID_ENUM on Android.
_GLES2_UNSUPPORTED_CAPS = {
    GL_POINT_SPRITE,
    GL_VERTEX_PROGRAM_POINT_SIZE,
    GL_PROGRAM_POINT_SIZE,
    GL_LIGHTING,
    GL_TEXTURE_1D,
}

_orig_glEnable = glEnable
_orig_glDisable = glDisable

def glEnable(cap):
    if cap in _GLES2_UNSUPPORTED_CAPS:
        return
    _orig_glEnable(cap)

def glDisable(cap):
    if cap in _GLES2_UNSUPPORTED_CAPS:
        return
    _orig_glDisable(cap)

_GLES2_UNSUPPORTED_CAPS = {
    GL_POINT_SPRITE,
    GL_VERTEX_PROGRAM_POINT_SIZE,
    GL_PROGRAM_POINT_SIZE,
    GL_LIGHTING,
    GL_TEXTURE_1D,
    GL_LINE_SMOOTH,
    GL_POLYGON_SMOOTH,
    GL_POINT_SMOOTH,
    GL_MULTISAMPLE,
}

# ---------------------------------------------------------------------------
# 3. No-Op Stubs for Legacy Fixed-Function Calls
# ---------------------------------------------------------------------------
def _noop(*args, **kwargs):
    pass

glMatrixMode = _noop
glLoadIdentity = _noop
glPushMatrix = _noop
glPopMatrix = _noop
glMultMatrixf = _noop
glMultMatrixd = _noop
glTranslatef = _noop
glRotatef = _noop
glScalef = _noop
glOrtho = _noop
glFrustum = _noop
glPolygonMode = _noop
glColor3f = _noop
glColor4f = _noop
glBegin = _noop
glEnd = _noop
glVertex2f = _noop
glVertex3f = _noop
glTexCoord2f = _noop

_GLES2_UNSUPPORTED_HINTS = {
    GL_LINE_SMOOTH_HINT,
    GL_POLYGON_SMOOTH_HINT,
    GL_POINT_SMOOTH_HINT,
    GL_PERSPECTIVE_CORRECTION_HINT,
}

_orig_glHint = glHint

def glHint(target, mode):
    if target in _GLES2_UNSUPPORTED_HINTS:
        return
    _orig_glHint(target, mode)
