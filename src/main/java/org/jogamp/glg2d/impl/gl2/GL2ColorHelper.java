/*
 * Copyright 2015 Brandon Borkholder
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.jogamp.glg2d.impl.gl2;

import static org.jogamp.glg2d.impl.GLG2DNotImplemented.notImplemented;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;

import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2;
import com.jogamp.opengl.GL2GL3;

import org.jogamp.glg2d.GLGraphics2D;
import org.jogamp.glg2d.impl.AbstractColorHelper;

public class GL2ColorHelper extends AbstractColorHelper {
  protected GL2 gl;

  @Override
  public void setG2D(GLGraphics2D g2d) {
    super.setG2D(g2d);
    gl = g2d.getGLContext().getGL().getGL2();
  }


  @Override
  public void setColorNoRespectComposite(Color c) {
    setColor(gl, c, 1);
  }

  /**
   * Sets the current color with a call to glColor4*. But it respects the
   * AlphaComposite if any. If the AlphaComposite wants to pre-multiply an
   * alpha, pre-multiply it.
   */
  @Override
  public void setColorRespectComposite(Color c) {
    float alpha = 1;
    Composite composite = getComposite();
    if (composite instanceof AlphaComposite) {
      alpha = ((AlphaComposite) composite).getAlpha();
    }

    setColor(gl, c, alpha);
  }

  private void setColor(GL2 gl, Color c, float preMultiplyAlpha) {
    int rgb = c.getRGB();
    gl.glColor4ub((byte) (rgb >> 16 & 0xFF), (byte) (rgb >> 8 & 0xFF), (byte) (rgb & 0xFF), (byte) ((rgb >> 24 & 0xFF) * preMultiplyAlpha));
  }

  @Override
  public void setPaintMode() {
    notImplemented("setPaintMode()");
    // TODO Auto-generated method stub
  }

  @Override
  public void setXORMode(Color c) {
    notImplemented("setXORMode(Color)");
    // TODO Auto-generated method stub
  }

  @Override
  public void copyArea(int x, int y, int width, int height, int dx, int dy) {
    // pixels are copied in window coordinates, so transform everything first
    AffineTransform xform = g2d.getTransform();
    Rectangle src = xform.createTransformedShape(new Rectangle(x, y, width, height)).getBounds();
    Point2D delta = xform.deltaTransform(new Point(dx, dy), new Point2D.Double());

    int srcY = g2d.getCanvasHeight() - (src.y + src.height);
    resolveMultisampling(src.x, srcY, src.width, src.height);

    gl.glWindowPos2i(src.x + (int) Math.round(delta.getX()), srcY - (int) Math.round(delta.getY()));

    // copy the pixels as they are
    gl.glDisable(GL.GL_BLEND);
    gl.glCopyPixels(src.x, srcY, src.width, src.height, GL2GL3.GL_COLOR);
    gl.glEnable(GL.GL_BLEND);
  }

  /**
   * JOGL paints multisampled offscreen surfaces into one framebuffer and reads
   * from another, which only gets updated after painting. Update it now so the
   * current pixels can be read.
   */
  private void resolveMultisampling(int x, int y, int width, int height) {
    int drawBuffer = gl.getDefaultDrawFramebuffer();
    int readBuffer = gl.getDefaultReadFramebuffer();
    if (drawBuffer == readBuffer) {
      return;
    }

    // clipping would apply to this as well
    boolean scissor = gl.glIsEnabled(GL.GL_SCISSOR_TEST);
    gl.glDisable(GL.GL_SCISSOR_TEST);

    gl.glBindFramebuffer(GL.GL_READ_FRAMEBUFFER, drawBuffer);
    gl.glBindFramebuffer(GL.GL_DRAW_FRAMEBUFFER, readBuffer);
    gl.glBlitFramebuffer(x, y, x + width, y + height, x, y, x + width, y + height, GL.GL_COLOR_BUFFER_BIT, GL.GL_NEAREST);
    gl.glBindFramebuffer(GL.GL_READ_FRAMEBUFFER, readBuffer);
    gl.glBindFramebuffer(GL.GL_DRAW_FRAMEBUFFER, drawBuffer);

    if (scissor) {
      gl.glEnable(GL.GL_SCISSOR_TEST);
    }
  }
}
