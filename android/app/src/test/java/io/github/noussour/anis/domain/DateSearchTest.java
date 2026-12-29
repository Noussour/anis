package io.github.noussour.anis.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** FR-031: a khatma is found by the date as people write it. */
public class DateSearchTest {
    @Test
    public void understandsWhatPeopleWrite() {
        assertEquals("2027-02-08", DateSearch.pattern("2027-02-08"));
        assertEquals("2027-02-08", DateSearch.pattern("8/2/2027"));
        assertEquals("2027-02-08", DateSearch.pattern("٠٨/٠٢/٢٠٢٧"));
        assertEquals("2027-02-08", DateSearch.pattern("8 فيفري 2027"));
        assertEquals("2027-02-08", DateSearch.pattern("February 8, 2027"));
        assertEquals("____-02-08", DateSearch.pattern("8 فبراير"));
        assertEquals("____-02-08", DateSearch.pattern("08/02"));
        assertEquals("____-02-__", DateSearch.pattern("feb"));
        assertEquals("2027-02-__", DateSearch.pattern("02/2027"));
        assertEquals("2027-__-__", DateSearch.pattern("2027"));
        assertEquals("____-08-__", DateSearch.pattern("أوت"));
        assertEquals("____-08-__", DateSearch.pattern("Août"));
        assertEquals("2027-02-08", DateSearch.pattern("8 février 2027"));
    }

    @Test
    public void leavesOtherWordsAlone() {
        assertNull(DateSearch.pattern("ختمة رمضان"));
        assertNull(DateSearch.pattern("Ramadan 1448 family night"));
        assertNull(DateSearch.pattern("8"));
        assertNull(DateSearch.pattern("8/13/2027"));
        assertNull(DateSearch.pattern("Sara"));
        assertNull(DateSearch.pattern(""));
    }
}
