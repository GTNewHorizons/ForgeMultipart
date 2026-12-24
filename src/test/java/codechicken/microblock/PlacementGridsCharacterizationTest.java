package codechicken.microblock;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import codechicken.lib.vec.Rotation;
import codechicken.lib.vec.Vector3;
import codechicken.multipart.PartMap;

class PlacementGridsCharacterizationTest {

    @Test
    void faceGridKeepsCenterAxisTieAndStrictBoundarySelection() {
        for (int side = 0; side < 6; side++) {
            int s1 = (side + 2) % 6;
            int s2 = (side + 4) % 6;
            assertFaceSlot(side ^ 1, side, 0, 0);
            assertFaceSlot(side ^ 1, side, 0.249999, 0);
            assertFaceSlot(s1, side, 0.25, 0);
            assertFaceSlot(s1, side, 0.3, 0);
            assertFaceSlot(s1 ^ 1, side, -0.3, 0);
            assertFaceSlot(s2, side, 0, 0.3);
            assertFaceSlot(s2 ^ 1, side, 0, -0.3);
            assertFaceSlot(s2, side, 0.3, 0.3);
        }
    }

    @Test
    void faceEdgeGridKeepsItsConfiguredCenterSize() {
        FaceEdgeGrid hollowGrid = new FaceEdgeGrid(3 / 8d);
        for (int side = 0; side < 6; side++) {
            int s1 = (side + 2) % 6;
            assertEquals(side ^ 1, hollowGrid.getHitSlot(point(side, 0.374999, 0), side));
            assertEquals(s1, hollowGrid.getHitSlot(point(side, 0.375, 0), side));
        }
    }

    @Test
    void cornerGridKeepsAllQuadrantsForEveryHitSide() {
        int[][] expected = { { 8, 12, 10, 14 }, { 7, 11, 9, 13 }, { 9, 10, 13, 14 }, { 7, 8, 11, 12 },
                { 11, 13, 12, 14 }, { 7, 9, 8, 10 } };
        for (int side = 0; side < 6; side++) {
            int index = 0;
            for (double u : new double[] { -0.2, 0.2 }) {
                for (double v : new double[] { -0.2, 0.2 }) {
                    assertEquals(
                            expected[side][index++],
                            CornerPlacementGrid.INSTANCE.getHitSlot(cornerPoint(side, u, v), side));
                }
            }
        }
    }

    @Test
    void edgeGridKeepsCenterSingleAxisDiagonalAndBoundarySelection() {
        for (int side = 0; side < 6; side++) {
            int s1 = (side + 2) % 6;
            int s2 = (side + 4) % 6;
            assertEdgeSlot(-1, side, 0, 0);
            assertEdgeSlot(-1, side, 0.249999, 0.249999);
            assertEdgeSlot(PartMap.edgeBetween(side ^ 1, s2), side, 0.25, 0.25);
            assertEdgeSlot(PartMap.edgeBetween(side ^ 1, s1), side, 0.3, 0);
            assertEdgeSlot(PartMap.edgeBetween(side ^ 1, s1 ^ 1), side, -0.3, 0);
            assertEdgeSlot(PartMap.edgeBetween(side ^ 1, s2), side, 0, 0.3);
            assertEdgeSlot(PartMap.edgeBetween(side ^ 1, s2 ^ 1), side, 0, -0.3);
            assertEdgeSlot(PartMap.edgeBetween(s1, s2), side, 0.3, 0.3);
            assertEdgeSlot(PartMap.edgeBetween(s1 ^ 1, s2), side, -0.3, 0.3);
            assertEdgeSlot(PartMap.edgeBetween(s1, s2 ^ 1), side, 0.3, -0.3);
            assertEdgeSlot(PartMap.edgeBetween(s1 ^ 1, s2 ^ 1), side, -0.3, -0.3);
        }
    }

    private static void assertFaceSlot(int expected, int side, double u, double v) {
        Vector3 hit = point(side, u, v);
        assertEquals(expected, FacePlacementGrid.getHitSlot(hit, side));
        assertEquals(expected, FacePlacementGrid.INSTANCE.getHitSlot(hit, side));
    }

    private static void assertEdgeSlot(int expected, int side, double u, double v) {
        Vector3 hit = point(side, u, v);
        assertEquals(expected, EdgePlacementGrid.INSTANCE.getHitSlot(hit, side));
    }

    private static Vector3 point(int side, double u, double v) {
        int s1 = (side + 2) % 6;
        int s2 = (side + 4) % 6;
        return point(s1, s2, u, v);
    }

    private static Vector3 cornerPoint(int side, double u, double v) {
        int s1 = ((side & 6) + 3) % 6;
        int s2 = ((side & 6) + 5) % 6;
        return point(s1, s2, u, v);
    }

    private static Vector3 point(int s1, int s2, double u, double v) {
        Vector3 axis1 = Rotation.axes[s1];
        Vector3 axis2 = Rotation.axes[s2];
        return new Vector3(
                0.5 + axis1.x * u + axis2.x * v,
                0.5 + axis1.y * u + axis2.y * v,
                0.5 + axis1.z * u + axis2.z * v);
    }

}
