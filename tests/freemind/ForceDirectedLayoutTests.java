package tests.freemind;

import java.util.Arrays;
import java.util.List;

import accessories.plugins.ForceDirectedNodeDistributor;
import accessories.plugins.ForceDirectedNodeDistributor.NodeBox;
import junit.framework.TestCase;

public class ForceDirectedLayoutTests extends TestCase {

	public void testOverlappingNodesAreSeparated() {
		NodeBox a = new NodeBox("a", 0, 0, 100, 40, 0, false);
		NodeBox b = new NodeBox("b", 0, 20, 100, 40, 0, false);
		List<NodeBox> boxes = Arrays.asList(a, b);

		ForceDirectedNodeDistributor.distribute(boxes, 10, 50);

		assertFalse("nodes must not overlap", overlaps(a, b, 10));
		assertTrue("b should move down or a up",
				b.y + b.dy >= a.y + a.dy + a.h + 10 - 0.01
						|| a.y + a.dy >= b.y + b.dy + b.h + 10 - 0.01);
	}

	public void testAlreadySpacedNodesStayPut() {
		NodeBox a = new NodeBox("a", 0, 0, 100, 40, 0, false);
		NodeBox b = new NodeBox("b", 0, 60, 100, 40, 0, false);
		List<NodeBox> boxes = Arrays.asList(a, b);

		ForceDirectedNodeDistributor.distribute(boxes, 10, 50);

		assertEquals(0.0, a.dy, 0.01);
		assertEquals(0.0, b.dy, 0.01);
	}

	public void testThreeStackedNodesAllSeparated() {
		NodeBox a = new NodeBox("a", 0, 0, 100, 40, 0, false);
		NodeBox b = new NodeBox("b", 0, 10, 100, 40, 0, false);
		NodeBox c = new NodeBox("c", 0, 20, 100, 40, 0, false);
		List<NodeBox> boxes = Arrays.asList(a, b, c);

		ForceDirectedNodeDistributor.distribute(boxes, 8, 80);

		assertFalse(overlaps(a, b, 8));
		assertFalse(overlaps(b, c, 8));
		assertFalse(overlaps(a, c, 8));
	}

	public void testFixedNodeDoesNotMove() {
		NodeBox fixed = new NodeBox("root", 0, 0, 100, 40, 0, true);
		NodeBox b = new NodeBox("b", 0, 10, 100, 40, 0, false);
		List<NodeBox> boxes = Arrays.asList(fixed, b);

		ForceDirectedNodeDistributor.distribute(boxes, 10, 50);

		assertEquals(0.0, fixed.dy, 0.001);
		assertFalse(overlaps(fixed, b, 10));
	}

	public void testDeterministic() {
		List<NodeBox> boxes1 = Arrays.asList(
				new NodeBox("a", 0, 0, 80, 30, 0, false),
				new NodeBox("b", 0, 10, 80, 30, 0, false),
				new NodeBox("c", 0, 15, 80, 30, 0, false));
		List<NodeBox> boxes2 = Arrays.asList(
				new NodeBox("a", 0, 0, 80, 30, 0, false),
				new NodeBox("b", 0, 10, 80, 30, 0, false),
				new NodeBox("c", 0, 15, 80, 30, 0, false));

		ForceDirectedNodeDistributor.distribute(boxes1, 6, 60);
		ForceDirectedNodeDistributor.distribute(boxes2, 6, 60);

		for (int i = 0; i < boxes1.size(); i++) {
			assertEquals(boxes1.get(i).dy, boxes2.get(i).dy, 0.0001);
		}
	}

	public void testHorizontalNonOverlapDoesNotPush() {
		NodeBox a = new NodeBox("a", 0, 0, 50, 40, 0, false);
		NodeBox b = new NodeBox("b", 200, 10, 50, 40, 0, false);
		List<NodeBox> boxes = Arrays.asList(a, b);

		ForceDirectedNodeDistributor.distribute(boxes, 10, 50);

		assertEquals(0.0, a.dy, 0.01);
		assertEquals(0.0, b.dy, 0.01);
		assertEquals(0.0, a.dx, 0.01);
		assertEquals(0.0, b.dx, 0.01);
	}

	public void testHorizontalOverlapIsSeparated() {
		NodeBox a = new NodeBox("a", 0, 0, 50, 40, 0, false);
		NodeBox b = new NodeBox("b", 20, 0, 50, 40, 0, false);
		List<NodeBox> boxes = Arrays.asList(a, b);

		ForceDirectedNodeDistributor.distribute(boxes, 10, 50);

		assertFalse("nodes must not overlap", overlaps(a, b, 10));
	}

	private boolean overlaps(NodeBox a, NodeBox b, double minGap) {
		double ax1 = a.x + a.dx;
		double ax2 = a.x + a.dx + a.w;
		double ay1 = a.y + a.dy;
		double ay2 = a.y + a.dy + a.h;
		double bx1 = b.x + b.dx;
		double bx2 = b.x + b.dx + b.w;
		double by1 = b.y + b.dy;
		double by2 = b.y + b.dy + b.h;
		boolean horiz = ax1 < bx2 + minGap && bx1 < ax2 + minGap;
		if (!horiz) {
			return false;
		}
		return ay1 < by2 + minGap && by1 < ay2 + minGap;
	}
}
