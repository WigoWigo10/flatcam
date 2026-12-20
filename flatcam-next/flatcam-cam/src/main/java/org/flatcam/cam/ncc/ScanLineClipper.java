package org.flatcam.cam.ncc;

import java.util.ArrayList;
import java.util.List;

import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.LinearRing;
import org.locationtech.jts.geom.MultiPolygon;
import org.locationtech.jts.geom.Polygon;

/**
 * Clips the axis-aligned Lines scan rows against a fixed safe area (PERF-02).
 *
 * <p>{@code line.intersection(safeArea)} rebuilds the topology graph of the entire safe area for
 * every row, including hundreds of pad holes far from that row. Rings whose envelope does not
 * touch the row create no intersection node and cannot change the location of any row point, and
 * the row's own edges enter the graph first, so dropping those rings leaves the clipped pieces,
 * their coordinates, order and direction unchanged. Kept rings and components preserve their
 * original order, and the same {@link Geometry#intersection} path (including its snapping
 * fallback) is used. Envelope tests are inclusive so tangent rings are always kept.
 */
final class ScanLineClipper {
    private final Geometry safeArea;
    private final GeometryFactory factory;
    private final List<Component> components = new ArrayList<>();
    private final boolean multi;

    private record Component(Polygon polygon, Envelope envelope, LinearRing[] holes, Envelope[] holeEnvelopes) {}

    ScanLineClipper(Geometry safeArea) {
        this.safeArea = safeArea;
        this.factory = safeArea.getFactory();
        this.multi = safeArea instanceof MultiPolygon;
        if (safeArea instanceof Polygon || safeArea instanceof MultiPolygon) {
            for (int i = 0; i < safeArea.getNumGeometries(); i++) {
                Polygon polygon = (Polygon) safeArea.getGeometryN(i);
                int count = polygon.getNumInteriorRing();
                LinearRing[] holes = new LinearRing[count];
                Envelope[] envelopes = new Envelope[count];
                for (int h = 0; h < count; h++) {
                    holes[h] = polygon.getInteriorRingN(h);
                    envelopes[h] = holes[h].getEnvelopeInternal();
                }
                components.add(new Component(polygon, polygon.getEnvelopeInternal(), holes, envelopes));
            }
        }
    }

    /** Equivalent to {@code line.intersection(safeArea)} for an axis-aligned two-point row. */
    Geometry clip(LineString line) {
        if (components.isEmpty()) {
            return line.intersection(safeArea);
        }
        Envelope row = line.getEnvelopeInternal();
        List<Polygon> kept = new ArrayList<>();
        boolean reduced = false;
        for (Component component : components) {
            if (!component.envelope().intersects(row)) {
                reduced = true;
                continue;
            }
            List<LinearRing> holes = new ArrayList<>();
            for (int h = 0; h < component.holes().length; h++) {
                if (component.holeEnvelopes()[h].intersects(row)) {
                    holes.add(component.holes()[h]);
                }
            }
            if (holes.size() == component.holes().length) {
                kept.add(component.polygon());
            } else {
                reduced = true;
                kept.add(factory.createPolygon(component.polygon().getExteriorRing(), holes.toArray(LinearRing[]::new)));
            }
        }
        if (!reduced) {
            return line.intersection(safeArea);
        }
        if (kept.isEmpty()) {
            return factory.createLineString();
        }
        Geometry target = multi ? factory.createMultiPolygon(kept.toArray(Polygon[]::new)) : kept.get(0);
        return line.intersection(target);
    }
}
