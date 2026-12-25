package io.github.noussour.anis.domain;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** The same cases as RibbonTests on iPhone. */
public class RibbonTest {
    @Test
    public void followsOnlySomeoneWhoReadsOn() {
        assertEquals("the next page", 21, Ribbon.next(12, 10, 20, 21));
        assertEquals("a little further", 15, Ribbon.next(12, 10, 20, 15));
        assertEquals("verses were skipped", 12, Ribbon.next(12, 10, 20, 22));
        assertEquals("nothing was read", 12, Ribbon.next(12, 10, 20, 12));
        assertEquals("looking back", 12, Ribbon.next(12, 10, 20, 3));
        assertEquals("reading somewhere else", 300, Ribbon.next(300, 10, 20, 21));
        assertEquals(21, Ribbon.next(21, 10, 20, 21));
    }
}
