package codechicken.microblock;

import org.lwjgl.opengl.GL11;

import codechicken.lib.vec.BlockCoord;
import codechicken.lib.vec.Rotation;
import codechicken.lib.vec.Vector3;

public interface PlacementGrid {

    int getHitSlot(Vector3 hit, int side);

    default void render(Vector3 hit, int side) {
        glTransformFace(hit, side);
        GL11.glLineWidth(2);
        GL11.glColor4f(0, 0, 0, 1);
        GL11.glBegin(GL11.GL_LINES);
        drawLines();
        GL11.glEnd();
        GL11.glPopMatrix();
    }

    default void drawLines() {}

    default void glTransformFace(Vector3 hit, int side) {
        BlockCoord pos = new BlockCoord(hit);
        GL11.glPushMatrix();
        GL11.glTranslated(pos.x + 0.5, pos.y + 0.5, pos.z + 0.5);
        Rotation.sideRotations[side].glApply();
        Vector3 rotatedHit = new Vector3(pos.x + 0.5, pos.y + 0.5, pos.z + 0.5).subtract(hit)
                .apply(Rotation.sideRotations[side ^ 1].inverse());
        GL11.glTranslated(0, rotatedHit.y - 0.002, 0);
    }
}
