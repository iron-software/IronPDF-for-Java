package com.ironsoftware.ironpdf.text;

import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Groups the text objects of a page into blocks, lines and spans. Port of TextStructureBuilder of IronPDF for .NET.
 * The thresholds must stay the same, so both products return the same blocks.
 */
public final class TextStructureBuilder {

    private static final Comparator<PdfTextObject> TOP_TO_BOTTOM =
            Comparator.comparingDouble((PdfTextObject o) -> -baselineOf(o)).thenComparingDouble(TextStructureBuilder::xOf);

    private TextStructureBuilder() {
    }

    /**
     * Groups the text objects of one page, in reading order. Rotated text gives one block for each text object, after
     * the horizontal text.
     *
     * @param textObjects the text objects of one page
     * @return the blocks
     */
    public static List<PdfTextBlock> build(List<PdfTextObject> textObjects) {
        List<PdfTextObject> horizontal = new ArrayList<>();
        List<PdfTextObject> rotated = new ArrayList<>();
        for (PdfTextObject object : textObjects) {
            if (!object.getContents().isEmpty()) {
                (isRotated(object) ? rotated : horizontal).add(object);
            }
        }
        List<LineCluster> clusters = clusterByBaseline(horizontal);
        mergeSubAndSuperscripts(clusters);

        List<List<PdfTextLine>> groups = new ArrayList<>();
        LineCluster previous = null;
        double previousFontSize = 0;
        for (LineCluster cluster : clusters) {
            PdfTextLine line = toLine(cluster.objects);
            double fontSize = line.getSpans().stream().mapToDouble(PdfTextSpan::getFontSize).max().orElse(0);
            // superscripts and subscripts are not line spacing. 1.6 keeps a line height of up to 1.5 together.
            if (previous == null || previous.baseline - cluster.baseline - cluster.rise() - previous.drop()
                    > 1.6 * Math.min(previousFontSize, fontSize)) {
                groups.add(new ArrayList<>());
            }
            groups.get(groups.size() - 1).add(line);
            previous = cluster;
            previousFontSize = fontSize;
        }

        rotated.sort(TOP_TO_BOTTOM);
        for (PdfTextObject object : rotated) {
            groups.add(Collections.singletonList(toLine(Collections.singletonList(object))));
        }
        return groups.stream().map(PdfTextBlock::new).collect(Collectors.toList());
    }

    static Rectangle2D.Double union(List<Rectangle2D.Double> boxes) {
        Rectangle2D.Double result = new Rectangle2D.Double();
        boolean first = true;
        for (Rectangle2D.Double box : boxes) {
            // like .NET, ignore a box that was never set
            if (isUnset(box)) {
                continue;
            }
            if (first) {
                result.setRect(box);
                first = false;
            } else {
                Rectangle2D.union(result, box, result);
            }
        }
        return result;
    }

    private static boolean isUnset(Rectangle2D.Double box) {
        return box.x == 0 && box.y == 0 && box.width == 0 && box.height == 0;
    }

    private static double baselineOf(PdfTextObject object) {
        return object.getMatrix().getTranslateY();
    }

    private static double xOf(PdfTextObject object) {
        return object.getMatrix().getTranslateX();
    }

    /** True when the baseline is more than about 2 degrees away from the horizontal, or the text is upside down. */
    private static boolean isRotated(PdfTextObject object) {
        AffineTransform matrix = object.getMatrix();
        return matrix.getScaleX() <= 0 || Math.abs(matrix.getShearY()) > 0.035 * Math.abs(matrix.getScaleX());
    }

    private static double horizontalGap(Rectangle2D.Double a, Rectangle2D.Double b) {
        if (isUnset(a) || isUnset(b)) {
            return 0;
        }
        return Math.max(0, Math.max(b.x - a.getMaxX(), a.x - b.getMaxX()));
    }

    private static List<LineCluster> clusterByBaseline(List<PdfTextObject> objects) {
        List<PdfTextObject> sorted = new ArrayList<>(objects);
        sorted.sort(TOP_TO_BOTTOM);
        List<LineCluster> clusters = new ArrayList<>();
        LineCluster current = null;
        for (PdfTextObject object : sorted) {
            // use the smaller font, so that large text (for example a stamp) does not pull in a nearby line
            if (current != null && Math.abs(baselineOf(object) - current.baseline)
                    <= Math.max(0.5, 0.1 * Math.min(object.getEffectiveFontSize(), current.fontSize))) {
                current.add(object);
            } else {
                current = new LineCluster(object);
                clusters.add(current);
            }
        }
        return clusters;
    }

    private static void mergeSubAndSuperscripts(List<LineCluster> clusters) {
        int index = 0;
        while (index < clusters.size()) {
            int host = findHost(clusters, index);
            if (host < 0) {
                index++;
                continue;
            }
            clusters.get(host).absorb(clusters.get(index));
            clusters.remove(index);
            // look at the previous line again: it can now be next to the larger host
            index = Math.max(0, Math.min(index, host) - 1);
        }
    }

    /** Index of the neighbour line that the line at index is a superscript or subscript of, or -1. */
    private static int findHost(List<LineCluster> clusters, int index) {
        LineCluster candidate = clusters.get(index);
        int best = -1;
        double bestDistance = Double.MAX_VALUE;
        for (int neighbour : new int[]{index - 1, index + 1}) {
            if (neighbour < 0 || neighbour >= clusters.size()) {
                continue;
            }
            LineCluster host = clusters.get(neighbour);
            if (host.fontSize <= 0 || candidate.fontSize > 0.9 * host.fontSize
                    || candidate.fontSize < 0.5 * host.fontSize) {
                continue;
            }
            double distance = Math.abs(candidate.baseline - host.baseline);
            // text close to the size of the line must touch it, so two lines of slightly different size stay separate
            double maxGap = candidate.fontSize <= 0.75 * host.fontSize ? 2 * host.fontSize : 0.25 * host.fontSize;
            if (distance > 0.5 * host.fontSize || horizontalGap(candidate.box, host.box) > maxGap) {
                continue;
            }
            if (distance < bestDistance) {
                best = neighbour;
                bestDistance = distance;
            }
        }
        return best;
    }

    private static PdfTextLine toLine(List<PdfTextObject> objects) {
        List<PdfTextObject> sorted = new ArrayList<>(objects);
        sorted.sort(Comparator.comparingDouble(TextStructureBuilder::xOf));
        List<List<PdfTextObject>> groups = new ArrayList<>();
        PdfTextObject previous = null;
        for (PdfTextObject object : sorted) {
            if (previous == null || previous.getFontObjectNumber() != object.getFontObjectNumber()
                    || Math.abs(previous.getEffectiveFontSize() - object.getEffectiveFontSize()) >= 0.05
                    || !previous.getColor().equals(object.getColor())) {
                groups.add(new ArrayList<>());
            }
            groups.get(groups.size() - 1).add(object);
            previous = object;
        }
        return new PdfTextLine(groups.stream().map(PdfTextSpan::new).collect(Collectors.toList()));
    }

    /** Text objects on one baseline, with the superscripts and subscripts that were merged into it. */
    private static final class LineCluster {
        final List<PdfTextObject> objects = new ArrayList<>();
        double baseline;
        double fontSize;
        Rectangle2D.Double box;
        /** Box without the merged superscripts and subscripts */
        private Rectangle2D.Double baseBox;

        LineCluster(PdfTextObject first) {
            objects.add(first);
            baseline = baselineOf(first);
            fontSize = first.getEffectiveFontSize();
            box = first.getBoundingBox();
            baseBox = box;
        }

        void add(PdfTextObject object) {
            objects.add(object);
            box = union(Arrays.asList(box, object.getBoundingBox()));
            baseBox = union(Arrays.asList(baseBox, object.getBoundingBox()));
            // the baseline of the line follows its largest font
            if (object.getEffectiveFontSize() > fontSize) {
                baseline = baselineOf(object);
                fontSize = object.getEffectiveFontSize();
            }
        }

        void absorb(LineCluster smaller) {
            objects.addAll(smaller.objects);
            box = union(Arrays.asList(box, smaller.box));
        }

        /** How far merged superscripts reach above the text of the line */
        double rise() {
            return isUnset(baseBox) ? 0
                    : Math.max(0, box.getMaxY() - Math.max(baseBox.getMaxY(), baseline + 0.75 * fontSize));
        }

        /** How far merged subscripts reach below the text of the line */
        double drop() {
            return isUnset(baseBox) ? 0
                    : Math.max(0, Math.min(baseBox.y, baseline - 0.2 * fontSize) - box.y);
        }
    }
}
