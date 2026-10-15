package br.com.petrick.bausarcanos;

/** Local coordinates of the approved north-facing model. No geometry is changed. */
public final class LidMotion {
 public static final float HINGE_Y=10f/16f;
 public static final float HINGE_Z=15.15f/16f;
 private LidMotion(){}
 public static float angleDegrees(float previous,float current,float partial){
  float open=Math.max(0f,Math.min(1f,previous+(current-previous)*partial));
  return 90f*(1f-(float)Math.pow(1f-open,3));
 }
}
