package android.opengl;
/** Column-major 4x4 math, same meaning as Android's. Laptop tests only. */
public class Matrix {
    public static void setIdentityM(float[] m, int o) { for (int i = 0; i < 16; i++) m[o + i] = i % 5 == 0 ? 1 : 0; }
    public static void multiplyMM(float[] r, int ro, float[] a, int ao, float[] b, int bo) {
        float[] t = new float[16];
        for (int c = 0; c < 4; c++) for (int w = 0; w < 4; w++) for (int k = 0; k < 4; k++) t[c * 4 + w] += a[ao + k * 4 + w] * b[bo + c * 4 + k];
        System.arraycopy(t, 0, r, ro, 16);
    }
    public static void multiplyMV(float[] r, int ro, float[] a, int ao, float[] v, int vo) {
        float[] t = new float[4];
        for (int w = 0; w < 4; w++) for (int k = 0; k < 4; k++) t[w] += a[ao + k * 4 + w] * v[vo + k];
        System.arraycopy(t, 0, r, ro, 4);
    }
    public static void setRotateM(float[] m, int o, float deg, float x, float y, float z) {
        double n = Math.sqrt(x * x + y * y + z * z), a = Math.toRadians(deg), c = Math.cos(a), s = Math.sin(a), d = 1 - c;
        double ux = x / n, uy = y / n, uz = z / n;
        double[] v = {ux * ux * d + c, uy * ux * d + uz * s, uz * ux * d - uy * s, 0, ux * uy * d - uz * s, uy * uy * d + c, uz * uy * d + ux * s, 0,
                ux * uz * d + uy * s, uy * uz * d - ux * s, uz * uz * d + c, 0, 0, 0, 0, 1};
        for (int i = 0; i < 16; i++) m[o + i] = (float) v[i];
    }
    public static void rotateM(float[] m, int o, float deg, float x, float y, float z) {
        float[] r = new float[16]; setRotateM(r, 0, deg, x, y, z); multiplyMM(m, o, m.clone(), o, r, 0);
    }
    public static void rotateM(float[] rm, int ro, float[] m, int o, float deg, float x, float y, float z) {
        float[] r = new float[16]; setRotateM(r, 0, deg, x, y, z); multiplyMM(rm, ro, m, o, r, 0);
    }
    public static void transposeM(float[] t, int to, float[] m, int o) { for (int i = 0; i < 4; i++) for (int j = 0; j < 4; j++) t[to + i * 4 + j] = m[o + j * 4 + i]; }
}
