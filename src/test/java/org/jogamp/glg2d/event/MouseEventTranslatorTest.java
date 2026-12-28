package org.jogamp.glg2d.event;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.AWTEvent;
import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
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

  @Test
  public void dragContinuesOutsideOfTarget() {
    send(MouseEvent.MOUSE_PRESSED, 50, MouseEvent.BUTTON1);
    send(MouseEvent.MOUSE_DRAGGED, 60, MouseEvent.NOBUTTON);
    events.clear();

    send(MouseEvent.MOUSE_EXITED, 150, MouseEvent.NOBUTTON);
    assertTrue("leaving the canvas must not end the drag", !ids().contains(MouseEvent.MOUSE_RELEASED));

    send(MouseEvent.MOUSE_DRAGGED, 150, MouseEvent.NOBUTTON);
    assertTrue(ids().contains(MouseEvent.MOUSE_DRAGGED));
    assertEquals(150, events.get(events.size() - 1).getX());

    events.clear();
    send(MouseEvent.MOUSE_RELEASED, 150, MouseEvent.BUTTON1);
    assertTrue(ids().contains(MouseEvent.MOUSE_RELEASED));
  }

  @Test
  public void releaseAfterDragKeepsButton() {
    send(MouseEvent.MOUSE_PRESSED, 50, MouseEvent.BUTTON1);
    send(MouseEvent.MOUSE_DRAGGED, 60, MouseEvent.NOBUTTON);
    events.clear();

    send(MouseEvent.MOUSE_RELEASED, 60, MouseEvent.BUTTON1);
    assertEquals(1, events.size());
    assertEquals(MouseEvent.MOUSE_RELEASED, events.get(0).getID());
    assertEquals(MouseEvent.BUTTON1, events.get(0).getButton());
  }

  @Test
  public void wheelKeepsScrollAmount() {
    translator.mouseWheelMoved(new MouseWheelEvent(target, MouseEvent.MOUSE_WHEEL, 0, 0, 50, 50, 0, false,
        MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, 2));
    assertEquals(6, ((MouseWheelEvent) events.get(0)).getUnitsToScroll());
  }

  @Test
  public void newtButtonModifiersAreTranslated() {
    int newt = com.jogamp.newt.event.InputEvent.BUTTON1_MASK | com.jogamp.newt.event.InputEvent.SHIFT_MASK;
    assertEquals(InputEvent.BUTTON1_MASK | InputEvent.SHIFT_MASK, NewtMouseEventTranslator.newtModifiers2Awt(newt));
  }
}
