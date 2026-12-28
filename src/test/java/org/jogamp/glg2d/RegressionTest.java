package org.jogamp.glg2d;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.TextAttribute;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.text.AttributedString;
import java.util.Arrays;
import java.util.Collection;

import javax.swing.JFrame;
import javax.swing.JPanel;

import org.jogamp.glg2d.impl.shader.GLShaderGraphics2D;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import com.jogamp.opengl.GL;
import com.jogamp.opengl.GLAutoDrawable;
import com.jogamp.opengl.GLCapabilities;
import com.jogamp.opengl.GLDrawableFactory;
import com.jogamp.opengl.util.awt.AWTGLReadBufferUtil;

/**
 * Renders offscreen with both pipelines and checks individual pixels, so no
 * user input is required.
 */
@RunWith(Parameterized.class)
public class RegressionTest {
  private static final int SIZE = 200;

  private interface Painting {
    void paint(GLGraphics2D g);
  }

  @Parameters(name = "shader={0}")
  public static Collection<Object[]> pipelines() {
    return Arrays.asList(new Object[] { false }, new Object[] { true });
  }

  private final boolean shader;

  public RegressionTest(boolean shader) {
    this.shader = shader;
  }

  /** Paints in black on a white background. */
  private BufferedImage render(final Painting painting) {
    GLCapabilities caps = GLG2DCanvas.getDefaultCapabalities();
    GLAutoDrawable drawable = GLDrawableFactory.getFactory(caps.getGLProfile())
        .createOffscreenAutoDrawable(null, caps, null, SIZE, SIZE);
    JPanel panel = new JPanel();
    panel.setSize(SIZE, SIZE);

    drawable.addGLEventListener(new GLG2DSimpleEventListener(panel) {
      @Override
      protected GLGraphics2D createGraphics2D(GLAutoDrawable d) {
        return shader ? new GLShaderGraphics2D() : new GLGraphics2D();
      }

      @Override
      protected void paintGL(GLGraphics2D g) {
        g.setColor(Color.white);
        g.fillRect(0, 0, SIZE, SIZE);
        g.setColor(Color.black);
        painting.paint(g);
        assertEquals("GL error", GL.GL_NO_ERROR, g.getGLContext().getGL().glGetError());
      }
    });

    try {
      drawable.display();
      drawable.getContext().makeCurrent();
      try {
        return new AWTGLReadBufferUtil(caps.getGLProfile(), false).readPixelsToBufferedImage(drawable.getGL(), true);
      } finally {
        drawable.getContext().release();
      }
    } finally {
      drawable.destroy();
    }
  }

  private static void assertPixel(BufferedImage img, int x, int y, Color expected) {
    assertEquals("pixel " + x + "," + y, Integer.toHexString(expected.getRGB()), Integer.toHexString(img.getRGB(x, y) | 0xff000000));
  }

  private static void assertSameImage(BufferedImage expected, BufferedImage actual) {
    for (int y = 0; y < SIZE; y++) {
      for (int x = 0; x < SIZE; x++) {
        assertPixel(actual, x, y, new Color(expected.getRGB(x, y)));
      }
    }
  }

  private static BufferedImage solid(Color c) {
    BufferedImage img = new BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g = img.createGraphics();
    g.setColor(c);
    g.fillRect(0, 0, 40, 40);
    g.dispose();
    return img;
  }

  @Test
  public void defaultFontIsUsable() {
    render(new Painting() {
      @Override
      public void paint(GLGraphics2D g) {
        assertNotNull(g.getFont());
        g.setFont(null);
        assertNotNull(g.getFont());
        g.drawString("text", 20, 20);
      }
    });
  }

  @Test
  public void fontMetrics() {
    render(new Painting() {
      @Override
      public void paint(GLGraphics2D g) {
        FontMetrics metrics = g.getFontMetrics(new Font(Font.SANS_SERIF, Font.PLAIN, 20));
        assertTrue(metrics.charWidth('W') > 0);
        assertEquals(metrics.charWidth('W'), metrics.charWidth((int) 'W'));
        assertTrue(metrics.getDescent() > 0);
      }
    });
  }

  @Test
  public void renderingHintsAreStored() {
    render(new Painting() {
      @Override
      public void paint(GLGraphics2D g) {
        assertNull(g.getRenderingHint(RenderingHints.KEY_ANTIALIASING));
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        assertEquals(RenderingHints.VALUE_ANTIALIAS_ON, g.getRenderingHint(RenderingHints.KEY_ANTIALIASING));
        // the usual save-and-restore idiom
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, null);
        assertNull(g.getRenderingHint(RenderingHints.KEY_ANTIALIASING));
      }
    });
  }

  @Test
  public void childAntialiasingDoesNotLeak() {
    render(new Painting() {
      @Override
      public void paint(GLGraphics2D g) {
        GL gl = g.getGLContext().getGL();
        boolean before = gl.glIsEnabled(GL.GL_MULTISAMPLE);
        Graphics2D child = (Graphics2D) g.create();
        child.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        child.dispose();
        assertEquals(before, gl.glIsEnabled(GL.GL_MULTISAMPLE));
      }
    });
  }

  @Test
  public void thickLineSurvivesRotation() {
    BufferedImage img = render(new Painting() {
      @Override
      public void paint(GLGraphics2D g) {
        g.rotate(Math.PI / 2, 100, 100);
        g.setStroke(new BasicStroke(20));
        g.drawLine(50, 100, 150, 100);
      }
    });
    assertPixel(img, 94, 100, Color.black);
    assertPixel(img, 105, 100, Color.black);
  }

  @Test
  public void fillArcLargerThanHalfCircle() {
    BufferedImage img = render(new Painting() {
      @Override
      public void paint(GLGraphics2D g) {
        g.fillArc(20, 20, 160, 160, 0, 270);
      }
    });
    assertPixel(img, 130, 70, Color.black);
    assertPixel(img, 70, 70, Color.black);
    assertPixel(img, 70, 130, Color.black);
    assertPixel(img, 120, 120, Color.white);
    assertPixel(img, 145, 145, Color.white);
  }

  @Test
  public void fillOpenArc() {
    BufferedImage img = render(new Painting() {
      @Override
      public void paint(GLGraphics2D g) {
        g.fill(new Arc2D.Double(20, 20, 160, 160, 0, 180, Arc2D.OPEN));
      }
    });
    assertPixel(img, 100, 60, Color.black);
    assertPixel(img, 100, 140, Color.white);
  }

  @Test
  public void imageBackgroundIsBehindImage() {
    BufferedImage img = render(new Painting() {
      @Override
      public void paint(GLGraphics2D g) {
        g.drawImage(solid(Color.blue), 10, 10, Color.red, null);
        g.drawImage(solid(new Color(0, 0, 0, 0)), 60, 10, Color.red, null);
        g.drawImage(solid(new Color(0, 0, 0, 0)), 110, 10, 150, 50, 0, 0, 40, 40, Color.red, null);
      }
    });
    assertPixel(img, 30, 30, Color.blue);
    assertPixel(img, 80, 30, Color.red);
    assertPixel(img, 130, 30, Color.red);
    assertPixel(img, 105, 30, Color.white);
  }

  @Test
  public void attributedStringDrawsEveryCharacter() {
    final Font font = new Font(Font.SANS_SERIF, Font.PLAIN, 24);
    BufferedImage expected = render(new Painting() {
      @Override
      public void paint(GLGraphics2D g) {
        g.setFont(font);
        g.drawString("WIDE", 20, 50);
      }
    });
    BufferedImage actual = render(new Painting() {
      @Override
      public void paint(GLGraphics2D g) {
        AttributedString text = new AttributedString("WIDE");
        text.addAttribute(TextAttribute.FONT, font);
        g.setFont(font);
        g.drawString(text.getIterator(), 20, 50);
      }
    });
    assertSameImage(expected, actual);
  }

  @Test
  public void setPaintWithColor() {
    BufferedImage img = render(new Painting() {
      @Override
      public void paint(GLGraphics2D g) {
        g.setPaint(Color.red);
        assertEquals(Color.red, g.getPaint());
        g.setPaint(null);
        g.fillRect(50, 50, 50, 50);
      }
    });
    assertPixel(img, 75, 75, Color.red);
  }

  @Test
  public void nullCompositeIsIgnored() {
    render(new Painting() {
      @Override
      public void paint(GLGraphics2D g) {
        g.setComposite(null);
        assertEquals(AlphaComposite.SrcOver, g.getComposite());
      }
    });
  }

  @Test
  public void emptyPolygonDrawsNothing() {
    render(new Painting() {
      @Override
      public void paint(GLGraphics2D g) {
        g.drawPolygon(new int[0], new int[0], 0);
        g.fillPolygon(new int[0], new int[0], 0);
        g.drawPolyline(new int[0], new int[0], 0);
      }
    });
  }

  @Test
  public void longThickPolylines() {
    render(new Painting() {
      @Override
      public void paint(GLGraphics2D g) {
        g.setStroke(new BasicStroke(5, BasicStroke.CAP_ROUND, BasicStroke.JOIN_MITER, 100));
        for (int n = 490; n < 530; n++) {
          int[] x = new int[n];
          int[] y = new int[n];
          for (int i = 0; i < n; i++) {
            x[i] = i;
            y[i] = 50 + (i & 1) * 10;
          }
          g.drawPolyline(x, y, n);
        }
      }
    });
  }

  @Test
  public void lineAfterCloseStartsAtSubpathStart() {
    BufferedImage img = render(new Painting() {
      @Override
      public void paint(GLGraphics2D g) {
        Path2D path = new Path2D.Double();
        path.moveTo(50, 50);
        path.lineTo(100, 50);
        path.lineTo(100, 100);
        path.closePath();
        path.lineTo(50, 150);
        g.setStroke(new BasicStroke(10));
        g.draw(path);
      }
    });
    assertPixel(img, 50, 120, Color.black);
  }

  @Test
  public void shortDashes() {
    BufferedImage img = render(new Painting() {
      @Override
      public void paint(GLGraphics2D g) {
        g.setStroke(new BasicStroke(2, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL, 10, new float[] { 5, 5 }, 0));
        g.drawLine(20, 50, 120, 50);
      }
    });
    for (int x = 20; x < 120; x += 10) {
      assertPixel(img, x + 2, 50, Color.black);
      assertPixel(img, x + 7, 50, Color.white);
    }
  }

  @Test
  public void copyAreaRespectsTransform() {
    if (shader) {
      return; // not implemented there
    }

    BufferedImage img = render(new Painting() {
      @Override
      public void paint(GLGraphics2D g) {
        g.translate(20, 20);
        g.scale(2, 2);
        g.setColor(Color.red);
        g.fillRect(0, 0, 20, 20);
        g.copyArea(0, 0, 20, 20, 40, 30);
      }
    });
    assertPixel(img, 30, 30, Color.red);
    assertPixel(img, 102, 82, Color.red);
    assertPixel(img, 138, 118, Color.red);
    assertPixel(img, 98, 78, Color.white);
    assertPixel(img, 142, 122, Color.white);
  }

  @Test
  public void panelKeepsOneMouseListener() throws Exception {
    if (shader) {
      return; // does not depend on the pipeline
    }

    GLG2DPanel panel = new GLG2DPanel(new JPanel());
    panel.setDrawableComponent(new JPanel());
    assertEquals(1, ((Component) panel.getGLDrawable()).getMouseListeners().length);

    // moving a panel to another window replaces the canvas
    JFrame frame = new JFrame();
    frame.setContentPane(panel);
    frame.setSize(SIZE, SIZE);
    frame.setVisible(true);
    Thread.sleep(500);
    panel.setGLDrawing(false);
    frame.dispose();

    Component canvas = (Component) panel.getGLDrawable();
    assertEquals(1, canvas.getMouseListeners().length);
    assertEquals(1, canvas.getMouseMotionListeners().length);
    assertEquals(1, canvas.getMouseWheelListeners().length);
    assertFalse("canvas must stay hidden while GL drawing is off", canvas.isVisible());
  }
}
