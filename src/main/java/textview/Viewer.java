package textview;

import javax.swing.*;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.HierarchyEvent;
import java.awt.event.HierarchyListener;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;


public class Viewer extends JComponent implements Scrollable {

    private static class TextLine {
        final String text;
        private int unwrappedWidth;
        private List<String> parts;
        private int wrappedLine;

        public TextLine(String text) {
            this.text = text;
            unwrappedWidth = -1;
        }

        public int doLayout(FontMetrics fm, int widthLimit, int wrappedLine) {
            this.wrappedLine = wrappedLine;
            if (unwrappedWidth < 0) {
                unwrappedWidth = fm.stringWidth(text);
            }
            if (unwrappedWidth <= widthLimit) {
                parts = null;
                return 1;
            }
            parts = new ArrayList<>();
            int start = 0;
            for (int pos = getWrapPosition(0, widthLimit, fm); pos >= 0;
                 pos = getWrapPosition(start, widthLimit, fm)) {
                parts.add(text.substring(start, pos));
                start = pos;
            }
            return parts.size();
        }

        private int getWrapPosition(int start, int widthLimit, FontMetrics fm) {
            if (start >= text.length()) {
                return -1;
            }
            String remainder = text.substring(start);
            int charLimit = getCharLimit(remainder, widthLimit, fm);
            int spacePos = remainder.lastIndexOf(' ', charLimit);
            return start + (spacePos > 0 ? spacePos : charLimit);
        }

        private int getCharLimit(String str, int widthLimit, FontMetrics fm) {
            int max = Math.min(Math.max(widthLimit / fm.stringWidth("M"), 1), str.length());
            int min = max;
            int maxWidth = fm.stringWidth(str.substring(0, max));
            int minWidth = maxWidth;

            while ((min > 1) && (minWidth > widthLimit)) {
                max = min;
                min = (max / 2) + (max % 2);
                maxWidth = minWidth;
                minWidth = fm.stringWidth(str.substring(0, min));
            }

            while ((max < str.length()) && (maxWidth < widthLimit)) {
                min = max;
                max = Math.min(max * 2, str.length());
                minWidth = maxWidth;
                maxWidth = fm.stringWidth(str.substring(0, max));
            }

            // Invariant: minWidth <= widthLimit < maxWidth
            while (max - min > 1) {
                int mid = (max + min) / 2;
                int midWidth = fm.stringWidth(str.substring(0, mid));
                if (midWidth > widthLimit) {
                    max = mid;
                    maxWidth = midWidth;
                } else {
                    min = mid;
                    minWidth = midWidth;
                }
            }
            return (maxWidth <= widthLimit) ? max : min;
        }

        public int getWrappedLine() {
            return wrappedLine;
        }

        public int hitTest(int y, int fontHeight) {
            if (fontHeight * wrappedLine > y) {
                return -1;
            }
            if (fontHeight * (wrappedLine + getWrappedPartsCount()) < y) {
                return 1;
            }
            return 0;
        }

        public int getWrappedLineAtOffset(int offset) {
            if (parts == null) {
                return wrappedLine;
            }
            int len = 0;
            for (int i = 0; i < parts.size(); i++) {
                String p = parts.get(i);
                if (offset < len + p.length()) {
                    return wrappedLine + i;
                }
                len += p.length();
            }
            return wrappedLine + parts.size() - 1;
        }

        public int getWrappedOffset(int x, int y, FontMetrics fm) {
            if (parts == null) {
                return 0;
            }
            int fh = fm.getHeight();
            int fd = fm.getDescent();
            int offset = 0;
            for (int i = 0; i < parts.size(); i++) {
                String p = parts.get(i);
                if (y <= fh * (wrappedLine + i + 1) - fd) {
                    if (p.isEmpty() || x <= fm.stringWidth(p.substring(0, 1))) {
                        return offset;
                    }
                    int limit = getCharLimit(p, x, fm);
                    return offset + limit;
                }
                offset += p.length();
            }
            return offset;
        }

        public int getWrappedPartsCount() {
            return parts == null ? 1 : parts.size();
        }

        public int getUnwrappedWidth() {
            return unwrappedWidth;
        }

        public void paint(Graphics g, FontMetrics fm, Rectangle clip) {
            int fh = fm.getHeight();
            int fd = fm.getDescent();
            int y = (wrappedLine + 1) * fh;
            if (parts == null) {
                g.drawString(text, 0, y - fd);
                return;
            }
            int first = Math.max((clip.y - y) / fh, 0);
            int last = Math.min((clip.y + clip.height - y) / fh + 1, parts.size() - 1);
            for (int i = first; i <= last; i++) {
                g.drawString(parts.get(i), 0, y + i * fh - fd);
            }
        }
    }

    private class ViewChangeListener implements ChangeListener, HierarchyListener, Runnable {
        private JViewport viewport;
        private final Rectangle viewBounds = new Rectangle();

        private int scrollLine = -1;
        private int scrollOffset = -1;

        public void wrappingChanged() {
            wrappingChanged(viewport.getViewPosition());
        }

        private void wrappingChanged(Point location) {
            updateScrollPosition(location);
            SwingUtilities.invokeLater(this);
        }

        public void stateChanged(ChangeEvent e) {
            Rectangle newRect = viewport.getViewRect();
            if (newRect.width != viewBounds.width || e == null) {
                wrappingChanged(newRect.getLocation());
            }
            viewBounds.setBounds(newRect);
        }

        private void updateScrollPosition(Point pos) {
            FontMetrics metrics = getFontMetrics(getFont());
            scrollLine = getLineNumberAt(pos.y + metrics.getHeight() / 2, metrics.getHeight());
            TextLine line = getLine(scrollLine);
            if (line != null) {
                scrollOffset = line.getWrappedOffset(pos.x, pos.y, metrics);
                if (scrollOffset > 0 && scrollOffset == line.text.length()) {
                    scrollLine++;
                    scrollOffset = 0;
                }
            }
        }

        public void hierarchyChanged(HierarchyEvent e) {
            if (e.getSource() != Viewer.this ||
                (e.getChangeFlags() & HierarchyEvent.PARENT_CHANGED) == 0) {
                return;
            }

            Container parent = getParent();
            if (viewport != null) {
                viewport.removeChangeListener(this);
            }
            viewport = (parent instanceof JViewport) ? (JViewport) parent : null;
            if (viewport != null) {
                viewport.addChangeListener(this);
            }
        }

        public void run() {
            if (viewport == null) {
                return;
            }
            TextLine line = getLine(scrollLine);
            if (line != null) {
                FontMetrics metrics = getFontMetrics(getFont());
                int wrappedLine = line.getWrappedLineAtOffset(scrollOffset);
                Point pos = viewport.getViewPosition();
                pos.y = wrappedLine * metrics.getHeight();
                viewport.setViewPosition(pos);
            }
            scrollLine = -1;
            scrollOffset = -1;
        }
    }

    private List<TextLine> lines = new ArrayList<>();
    private int widthLimit;
    private int unwrappedWidth;

    private boolean wrapped;

    private final ViewChangeListener viewChangeListener = new ViewChangeListener();

    public Viewer() {
        lines.add(new TextLine(""));
        wrapped = true;

        setFocusable(true);
        setOpaque(true);
        setFont(new Font("Times New Roman", Font.PLAIN, 16));
        setBackground(Color.white);
        setForeground(Color.black);
        setCursor(Cursor.getDefaultCursor());

        addHierarchyListener(viewChangeListener);
        addComponentListener(new ComponentAdapter() {
        });
    }

    public void setFont(Font f) {
        super.setFont(f);

        revalidate();
        repaint();
    }

    private void layoutText(int newWidthLimit) {
        if (newWidthLimit == this.widthLimit) {
            return;
        }
        if (newWidthLimit <= 0) {
            layoutText(Integer.MAX_VALUE);
        }
        if (this.widthLimit != newWidthLimit) {
            this.widthLimit = newWidthLimit;
            unwrappedWidth = 0;
        }
        FontMetrics metrics = getFontMetrics(getFont());

        int wrappedLine = 0;
        for (TextLine line : lines) {
            wrappedLine += line.doLayout(metrics, newWidthLimit, wrappedLine);
            unwrappedWidth = Math.max(unwrappedWidth, line.getUnwrappedWidth());
        }
    }

    public void setText(String text) {
        lines.clear();

        int start = 0;
        int end = text.indexOf("\n");
        while (end >= 0) {
            lines.add(new TextLine(text.substring(start, end)));
            start = end + 1;
            end = text.indexOf("\n", start);
        }
        lines.add(new TextLine(text.substring(start)));

        revalidate();
        repaint();
    }

    public void setText(File file) {
        List<TextLine> newLines = new ArrayList<>();
        try {
            BufferedReader br = new BufferedReader(new FileReader(file));
            for (String line = br.readLine(); line != null; line = br.readLine()) {
                newLines.add(new TextLine(line));
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        lines = newLines;

        revalidate();
        repaint();
    }

    public String getText() {
        if (lines.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int number = 0; number < getLineCount() - 1; number++) {
            sb.append(getLine(number));
            sb.append('\n');
        }
        sb.append(getLine(getLineCount() - 1));
        return sb.toString();
    }

    public void paint(Graphics g) {
        FontMetrics metrics = getFontMetrics(getFont());

        g.setColor(getBackground());
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setColor(Color.black);

        Rectangle clip = g.getClipBounds();
        g.setFont(getFont());

        int count = lines.size();
        int first = getLineNumberAt(clip.y, metrics.getHeight());
        int last = getLineNumberAt(clip.y + clip.height, metrics.getHeight());
        first = Math.min(Math.max(0, first), count - 1);
        last = Math.min(Math.max(0, last), count - 1);

        g.setColor(getForeground());
        for (int i = first; i <= last; i++) {
            var line = getLine(i);
            if (line != null) {
                line.paint(g, metrics, clip);
            }
        }
    }

    private int getLineNumberAt(int y, int fontHeight) {
        if (y < 0) {
            return -1;
        }
        if (y > getWrappedLineCount() * fontHeight) {
            return getLineCount() - 1;
        }

        int min = 0;
        int max = getLineCount() - 1;

        while (max - min > 1) {
            int mid = (max + min) / 2;
            TextLine line = getLine(mid);
            if (line != null) {
                int ht = line.hitTest(y, fontHeight);
                if (ht < 0) {
                    max = mid;
                } else if (ht > 0) {
                    min = mid;
                } else {
                    return mid;
                }
            }
        }

        TextLine line = getLine(min);
        if (line != null) {
            int ht = line.hitTest(y, fontHeight);
            return (ht == 0) ? min : max;
        }
        return min;
    }

    private TextLine getLine(int number) {
        if (number < 0 || number >= getLineCount()) {
            return null;
        }
        return lines.get(number);
    }

    private int getLineCount() {
        return lines.size();
    }

    private int getWrappedLineCount() {
        TextLine lastLine = getLine(getLineCount() - 1);
        if (lastLine != null) {
            return lastLine.getWrappedLine() + lastLine.getWrappedPartsCount();
        }
        return 0;
    }

    private Dimension getVisibleSize() {
        Container parent = getParent();
        if (parent instanceof JViewport) {
            Dimension size = parent.getSize();
            Insets ins = parent.getInsets();
            size.width -= ins.left + ins.right;
            size.height -= ins.top + ins.bottom;
            return size;
        }
        return getVisibleRect().getSize();
    }

    public Dimension getPreferredSize() {
        Dimension visibleSize = getVisibleSize();
        FontMetrics metrics = getFontMetrics(getFont());
        visibleSize.width = Math.max(visibleSize.width, metrics.stringWidth("M"));
        layoutText(wrapped ? visibleSize.width : Integer.MAX_VALUE);
        return new Dimension(Math.max(unwrappedWidth, visibleSize.width),
                Math.max(metrics.getHeight() * getWrappedLineCount(), visibleSize.height));
    }

    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
        FontMetrics metrics = getFontMetrics(getFont());
        switch (orientation) {
            case SwingConstants.VERTICAL:
                if (visibleRect.y % metrics.getHeight() > 0) {
                    return (direction > 0) ?
                            metrics.getHeight() - visibleRect.y % metrics.getHeight()
                            : visibleRect.y % metrics.getHeight();
                } else {
                    return metrics.getHeight();
                }
            case SwingConstants.HORIZONTAL:
                return metrics.stringWidth("M");
        }
        return 0;
    }

    public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
        FontMetrics metrics = getFontMetrics(getFont());
        return switch (orientation) {
            case SwingConstants.VERTICAL -> visibleRect.height - visibleRect.height % metrics.getHeight();
            case SwingConstants.HORIZONTAL -> metrics.stringWidth("M") * 20;
            default -> 0;
        };
    }

    public boolean getScrollableTracksViewportWidth() {
        return wrapped;
    }

    public boolean getScrollableTracksViewportHeight() {
        return false;
    }

    public void revalidate() {
        widthLimit = 0;
        super.revalidate();
    }

    public void setWrapped(boolean wrapped) {
        if (this.wrapped == wrapped) {
            return;
        }
        this.wrapped = wrapped;
        viewChangeListener.wrappingChanged();
        revalidate();
        repaint();
    }

    public boolean isWrapped() {
        return wrapped;
    }
}
