package com.h.imagelab
import android.graphics.Bitmap
import android.opengl.*
import android.opengl.GLES30.*
import java.nio.*

private const val VS = """#version 300 es
in vec2 p; void main(){ gl_Position=vec4(p,0.,1.); }"""
// Bicubic Catmull-Rom + penajaman
private const val FS = """#version 300 es
precision highp float; uniform sampler2D t; uniform vec2 off,outSize; uniform float sharp; out vec4 c;
float w(float x){x=abs(x); return x<1.?1.5*x*x*x-2.5*x*x+1.:x<2.?-.5*x*x*x+2.5*x*x-4.*x+2.:0.;}
vec4 bic(vec2 uv){ vec2 s=vec2(textureSize(t,0)); vec2 q=uv*s-.5,b=floor(q),f=q-b; vec4 a=vec4(0.);
 for(int j=-1;j<3;j++)for(int i=-1;i<3;i++) a+=texelFetch(t,clamp(ivec2(b)+ivec2(i,j),ivec2(0),ivec2(s)-1),0)*w(float(i)-f.x)*w(float(j)-f.y);
 return a; }
void main(){ vec2 uv=(gl_FragCoord.xy+off)/outSize, d=1./vec2(textureSize(t,0)); vec4 m=bic(uv);
 vec4 n=(bic(uv+vec2(d.x,0))+bic(uv-vec2(d.x,0))+bic(uv+vec2(0,d.y))+bic(uv-vec2(0,d.y)))*.25;
 c=clamp(m+(m-n)*sharp,0.,1.); }"""

fun gpuUpscale(src: Bitmap, scale: Int, sharp: Float, progress: (Float, Bitmap) -> Unit): Bitmap {
    val tile = 256
    val dpy = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    EGL14.eglInitialize(dpy, IntArray(2), 0, IntArray(2), 1)
    val cfg = arrayOfNulls<EGLConfig>(1)
    EGL14.eglChooseConfig(dpy, intArrayOf(EGL14.EGL_RENDERABLE_TYPE, 0x40, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
        EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_NONE), 0, cfg, 0, 1, IntArray(1), 0)
    val ctx = EGL14.eglCreateContext(dpy, cfg[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
    val sur = EGL14.eglCreatePbufferSurface(dpy, cfg[0], intArrayOf(EGL14.EGL_WIDTH, tile, EGL14.EGL_HEIGHT, tile, EGL14.EGL_NONE), 0)
    try {
        check(EGL14.eglMakeCurrent(dpy, sur, sur, ctx)) { "GPU tidak mendukung OpenGL ES 3" }
        val max = IntArray(1); glGetIntegerv(GL_MAX_TEXTURE_SIZE, max, 0)
        check(src.width <= max[0] && src.height <= max[0]) { "Gambar terlalu besar untuk GPU" }
        val prog = glCreateProgram()
        for ((type, code) in listOf(GL_VERTEX_SHADER to VS, GL_FRAGMENT_SHADER to FS)) {
            val s = glCreateShader(type); glShaderSource(s, code); glCompileShader(s); glAttachShader(prog, s)
        }
        glLinkProgram(prog); glUseProgram(prog)
        val tex = IntArray(1); glGenTextures(1, tex, 0); glBindTexture(GL_TEXTURE_2D, tex[0])
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST)
        GLUtils.texImage2D(GL_TEXTURE_2D, 0, src, 0)
        val quad = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer()
        quad.put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)).position(0)
        val p = glGetAttribLocation(prog, "p"); glEnableVertexAttribArray(p); glVertexAttribPointer(p, 2, GL_FLOAT, false, 0, quad)
        val w = src.width * scale; val h = src.height * scale
        glUniform2f(glGetUniformLocation(prog, "outSize"), w.toFloat(), h.toFloat())
        glUniform1f(glGetUniformLocation(prog, "sharp"), sharp)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(out)
        val buf = ByteBuffer.allocateDirect(tile * tile * 4)
        for (y in 0 until h step tile) for (x in 0 until w step tile) {
            val tw = minOf(tile, w - x); val th = minOf(tile, h - y)
            glViewport(0, 0, tw, th); glUniform2f(glGetUniformLocation(prog, "off"), x.toFloat(), y.toFloat())
            glDrawArrays(GL_TRIANGLE_STRIP, 0, 4)
            buf.clear(); glReadPixels(0, 0, tw, th, GL_RGBA, GL_UNSIGNED_BYTE, buf)
            val b = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888); b.copyPixelsFromBuffer(buf)
            canvas.drawBitmap(b, x.toFloat(), y.toFloat(), null); b.recycle()
            progress((y * w.toFloat() + (x + tw) * th) / (w.toFloat() * h), out)
        }
        return out
    } finally {
        EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(dpy, sur); EGL14.eglDestroyContext(dpy, ctx)
    }
}
