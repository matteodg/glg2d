package org.jogamp.glg2d.event;

import static org.junit.Assert.assertTrue;

import java.awt.AWTEvent;
import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JPanel;

import org.junit.Before;
import org.junit.Test;

public class MouseEventTranslatorTest {
  private final List<MouseEvent> events = new ArrayList<MouseEvent>();

  private AWTMouseEventTranslator translator;

  private JPanel target;

  @Before
  public void setup() {
    target = new JPanel(null);
    target.setSize(100, 100);
    translator = new AWTMouseEventTranslator(target) {
      @Override
      protected void publish(AWTEvent e) {
        events.add((MouseEvent) e);
      }
    };
  }

  private void send(int id, int x, int button) {
    translator.publishMouseEvent(id, 0, InputEvent.BUTTON1_MASK, 1, button, new Point(x, 50));
  }

  private List<Integer> ids() {
    List<Integer> ids = new ArrayList<Integer>();
    for (MouseEvent e : events) {
      ids.add(e.getID());
    }
    return ids;
  }

  @Test
  public void dragMayStartWithoutPriorEvent() {
    send(MouseEvent.MOUSE_DRAGGED, 50, MouseEvent.NOBUTTON);
    assertTrue(ids().contains(MouseEvent.MOUSE_DRAGGED));
  }
}
