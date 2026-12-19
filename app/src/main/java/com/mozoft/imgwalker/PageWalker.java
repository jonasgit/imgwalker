package com.mozoft.imgwalker;

import android.util.Log;

import org.htmlcleaner.HtmlCleaner;
import org.htmlcleaner.TagNode;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Walks from page to page, breadth first, collecting the images found on the way.
 *
 * The walking is done by one background thread; the other methods may be called from any thread.
 */
class PageWalker {
    private static final String TAG = "PageWalker";

    private static final int MAX_REMEMBERED = 10000;
    private static final int MAX_PAGE_BYTES = 10 * 1024 * 1024;

    private final LinkedHashSet<String> pageQueue = new LinkedHashSet<>();
    private final LinkedHashSet<String> imageQueue = new LinkedHashSet<>();
    private final LinkedHashSet<String> visitedPages = new LinkedHashSet<>();
    private final LinkedHashSet<String> visitedImages = new LinkedHashSet<>();

    private volatile boolean paused = false;

    /** While paused, {@link #nextImage()} returns null instead of fetching more pages. */
    void setPaused(boolean paused) {
        this.paused = paused;
    }

    /** True when there is nothing left to visit. */
    synchronized boolean isFinished() {
        return pageQueue.isEmpty() && imageQueue.isEmpty();
    }

    /**
     * Returns the address of the next image, fetching pages until one is found.
     * Returns null if paused or if there is nothing left to visit.
     */
    String nextImage() {
        while (!paused) {
            String page;
            synchronized (this) {
                String image = removeFirst(imageQueue);
                if (image != null) {
                    remember(visitedImages, image);
                    return image;
                }
                page = removeFirst(pageQueue);
                if (page == null) {
                    return null;
                }
                remember(visitedPages, page);
            }
            readPage(page);
        }
        return null;
    }

    private void readPage(String page) {
        Log.d(TAG, "readPage: " + page);
        try (Download download = Download.open(page)) {
            String type = download.getContentType();
            if (type != null && !type.contains("html")) {
                return;
            }
            parsePage(download.getUrl(), download.getStream(MAX_PAGE_BYTES));
        } catch (IOException | RuntimeException | StackOverflowError e) {
            // Broken pages are expected, just go on with the next one.
            Log.d(TAG, "Skipping " + page + ": " + e);
        }
    }

    /** Queues all links and images in the page. */
    void parsePage(URL baseURL, InputStream html) throws IOException {
        TagNode node = new HtmlCleaner().clean(html, "UTF-8");
        for (TagNode link : node.getElementsByName("a", true)) {
            addPage(resolve(baseURL, link.getAttributeByName("href")));
        }
        for (TagNode image : node.getElementsByName("img", true)) {
            addImage(resolve(baseURL, image.getAttributeByName("src")));
        }
    }

    /** Returns the absolute address, or null if it is not something that can be fetched. */
    static String resolve(URL baseURL, String href) {
        if (href == null) {
            return null;
        }
        try {
            URL url = new URL(baseURL, href.trim().replace("&amp;", "&").replace(" ", "%20"));
            if (!Download.isWebUrl(url)) {
                return null;
            }
            // Fragments only point out a place within the same page.
            String address = url.toExternalForm();
            int fragment = address.indexOf('#');
            return fragment < 0 ? address : address.substring(0, fragment);
        } catch (MalformedURLException e) {
            // For example javascript: or data:
            return null;
        }
    }

    synchronized void addPage(String page) {
        if (page != null && !visitedPages.contains(page) && pageQueue.size() < MAX_REMEMBERED) {
            pageQueue.add(page);
        }
    }

    private synchronized void addImage(String image) {
        if (image != null && !visitedImages.contains(image)) {
            imageQueue.add(image);
        }
    }

    /** The first pages in the queue, for continuing the walk later. */
    synchronized ArrayList<String> getQueuedPages(int max) {
        List<String> pages = new ArrayList<>(pageQueue);
        return new ArrayList<>(pages.subList(0, Math.min(max, pages.size())));
    }

    private static String removeFirst(LinkedHashSet<String> set) {
        Iterator<String> iterator = set.iterator();
        if (!iterator.hasNext()) {
            return null;
        }
        String first = iterator.next();
        iterator.remove();
        return first;
    }

    private static void remember(LinkedHashSet<String> visited, String address) {
        visited.add(address);
        if (visited.size() > MAX_REMEMBERED) {
            removeFirst(visited);
        }
    }
}
