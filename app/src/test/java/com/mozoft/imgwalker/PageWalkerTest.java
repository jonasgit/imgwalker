package com.mozoft.imgwalker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public class PageWalkerTest {
    private static PageWalker parse(String html) throws Exception {
        PageWalker walker = new PageWalker();
        walker.parsePage(new URL("https://example.com/dir/page.html"),
                new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)));
        return walker;
    }

    @Test
    public void findsLinksAndImages() throws Exception {
        PageWalker walker = parse("<A name=x>no href</A><a href='next.html#top'>n"
                + "<a href='next.html'>same</a><a href='mailto:a@b.se'>m</a>"
                + "<a href='javascript:void(0)'>j</a><a href='http://other.org/'>o</a>"
                + "<img><img src='data:image/gif;base64,R0lG'><IMG SRC='/a.jpg?x=1&amp;y=2'>"
                + "<img src='b c.png'><img src='//cdn.example.com/d.webp'>"
                + "<img src='file:///etc/hosts'>");
        assertEquals(Arrays.asList("https://example.com/dir/next.html", "http://other.org/"),
                walker.getQueuedPages(10));
        assertEquals("https://example.com/a.jpg?x=1&y=2", walker.nextImage());
        assertEquals("https://example.com/dir/b%20c.png", walker.nextImage());
        assertEquals("https://cdn.example.com/d.webp", walker.nextImage());
    }

    @Test
    public void showsEachImageOnce() throws Exception {
        PageWalker walker = parse("<img src='a.png'><img src='a.png'>");
        assertEquals("https://example.com/dir/a.png", walker.nextImage());
        assertTrue(walker.isFinished());
        assertNull(walker.nextImage());
    }

    @Test
    public void pauseKeepsTheQueue() throws Exception {
        PageWalker walker = parse("<img src='a.png'>");
        walker.setPaused(true);
        assertNull(walker.nextImage());
        assertFalse(walker.isFinished());
        walker.setPaused(false);
        assertEquals("https://example.com/dir/a.png", walker.nextImage());
    }

    @Test
    public void validatesSettings() {
        assertEquals("https://example.com", Prefs.parseUrl(" https://example.com "));
        assertNull(Prefs.parseUrl("example.com"));
        assertNull(Prefs.parseUrl("file:///etc/hosts"));
        assertNull(Prefs.parseUrl("https://"));
        assertEquals(3, Prefs.parseShowTime("3"));
        assertEquals(0, Prefs.parseShowTime("0"));
        assertEquals(0, Prefs.parseShowTime(""));
        assertEquals(0, Prefs.parseShowTime("99999999999"));
    }

    @Test
    public void filtersAndScalesImages() {
        assertFalse(ImageLoader.isWorthShowing(-1, -1));
        assertFalse(ImageLoader.isWorthShowing(60, 70));
        assertFalse(ImageLoader.isWorthShowing(900, 300));
        assertTrue(ImageLoader.isWorthShowing(800, 300));
        assertEquals(1, ImageLoader.sampleSize(3000, 2000, 2400));
        assertEquals(4, ImageLoader.sampleSize(10000, 3500, 2400));
    }
}
