package org.flatcam.cam.ncc;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Random;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.*;
import org.locationtech.jts.io.WKTReader;
import org.locationtech.jts.operation.buffer.BufferParameters;
import org.flatcam.cam.ncc.geosbuffer.GeosBufferOp;

/** PERF-02: the ring-filtered row clip must be byte-identical to {@code line.intersection(safeArea)}. */
class ScanLineClipperTest {
    private static final GeometryFactory F = new GeometryFactory();

    private static void assertSameEveryRow(Geometry area, double step) {
        var clipper = new ScanLineClipper(area);
        Envelope e = area.getEnvelopeInternal();
        int rows = 0;
        for (double y = e.getMaxY() + step; y >= e.getMinY() - step; y -= step, rows++) {
            LineString row = F.createLineString(new Coordinate[]{new Coordinate(e.getMinX() - 1, y), new Coordinate(e.getMaxX() + 1, y)});
            assertEquals(row.intersection(area).toText(), clipper.clip(row).toText(), "row y=" + y);
            double x = e.getMinX() + (rows * 0.37) % e.getWidth();
            LineString column = F.createLineString(new Coordinate[]{new Coordinate(x, e.getMaxY() + 1), new Coordinate(x, e.getMinY() - 1)});
            assertEquals(column.intersection(area).toText(), clipper.clip(column).toText(), "column x=" + x);
        }
        assertTrue(rows > 10);
    }

    @Test void polygonWithManyHolesIncludingTangentAndCollinearRows() throws Exception {
        Geometry area = new WKTReader().read("POLYGON((0 0,40 0,40 20,0 20,0 0),"
                + "(2 2,4 2,4 4,2 4,2 2),(10 5,12 5,12 7,10 7,10 5),(20 2,22 2,22 10,20 10,20 2),"
                + "(30 15,33 15,33 18,30 18,30 15),(5 10,8 10,8 12,5 12,5 10))");
        assertSameEveryRow(area, 0.5); // rows at y=2,4,5,7,10,12,15,18 run along hole edges
    }

    @Test void multiPolygonWithDistantComponentsAndBufferedPads() {
        var random = new Random(42);
        Geometry board = F.toGeometry(new Envelope(0, 60, 0, 30));
        for (int i = 0; i < 120; i++) {
            Geometry pad = F.createPoint(new Coordinate(2 + random.nextDouble() * 56, 2 + random.nextDouble() * 26))
                    .buffer(0.3 + random.nextDouble() * 0.6, 8);
            board = board.difference(pad);
        }
        Geometry eroded = GeosBufferOp.bufferOp(board, -0.2, new BufferParameters(8));
        Geometry multi = eroded.union(F.toGeometry(new Envelope(70, 90, 40, 45)));
        assertInstanceOf(MultiPolygon.class, multi);
        assertSameEveryRow(eroded, 0.17);
        assertSameEveryRow(multi, 0.23);
    }

    @Test void rowOutsideEveryComponentIsEmpty() {
        Geometry area = F.toGeometry(new Envelope(0, 10, 0, 10));
        LineString row = F.createLineString(new Coordinate[]{new Coordinate(0, 50), new Coordinate(10, 50)});
        assertTrue(new ScanLineClipper(area).clip(row).isEmpty());
        assertTrue(row.intersection(area).isEmpty());
    }
}
