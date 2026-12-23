package accessories.plugins;

import java.util.List;

/**
 * Pure-math force-directed distributor for node rectangles.
 * <p>
 * Resolves overlaps (with a minimum gap) between axis-aligned node boxes that
 * overlap on both axes, by iteratively applying repulsive forces along the
 * axis of least penetration (2D). Boxes marked {@code fixed} are not moved;
 * other boxes absorb the needed displacement.
 * </p>
 */
public class ForceDirectedNodeDistributor {

	public static final class NodeBox {
		public final String id;
		public final double x;
		public final double y;
		public final double w;
		public final double h;
		public final double baseY;
		public final boolean fixed;
		/** Horizontal displacement to add to the node's current x / hGap. */
		public double dx;
		/** Vertical displacement to add to the node's current y / shiftY. */
		public double dy;

		public NodeBox(String id, double x, double y, double w, double h,
				double baseY, boolean fixed) {
			this.id = id;
			this.x = x;
			this.y = y;
			this.w = w;
			this.h = h;
			this.baseY = baseY;
			this.fixed = fixed;
			this.dx = 0.0;
			this.dy = 0.0;
		}

		double left() {
			return x + dx;
		}

		double right() {
			return x + dx + w;
		}

		double top() {
			return y + dy;
		}

		double bottom() {
			return y + dy + h;
		}

		double centerX() {
			return x + dx + w / 2.0;
		}

		double centerY() {
			return y + dy + h / 2.0;
		}
	}

	private ForceDirectedNodeDistributor() {
	}

	/**
	 * Distributes boxes so that overlapping boxes are separated by at least
	 * {@code minGap} on one axis.
	 *
	 * @param boxes
	 *            boxes to distribute (mutated in place: {@code dx}, {@code dy})
	 * @param minGap
	 *            minimum gap in the same units as box coordinates
	 * @param maxIterations
	 *            maximum relaxation iterations
	 */
	public static void distribute(List<NodeBox> boxes, double minGap,
			int maxIterations) {
		distribute(boxes, minGap, maxIterations, 10.0);
	}

	/**
	 * @param horizontalNudgePx
	 *            horizontal spread amount applied when separating vertically
	 */
	public static void distribute(List<NodeBox> boxes, double minGap,
			int maxIterations, double horizontalNudgePx) {
		if (boxes == null || boxes.size() < 2) {
			return;
		}
		final double gap = Math.max(0.0, minGap);
		final int iterations = Math.max(1, maxIterations);
		for (int iter = 0; iter < iterations; iter++) {
			boolean moved = false;
			for (int i = 0; i < boxes.size(); i++) {
				NodeBox a = boxes.get(i);
				for (int j = i + 1; j < boxes.size(); j++) {
					NodeBox b = boxes.get(j);
					if (!overlaps(a, b, gap)) {
						continue;
					}
					moved = true;
					applyRepulsion(a, b, gap, horizontalNudgePx);
				}
			}
			if (!moved) {
				return;
			}
		}
	}

	private static boolean overlaps(NodeBox a, NodeBox b, double gap) {
		return horizontalPenetration(a, b, gap) > 0.0
				&& verticalPenetration(a, b, gap) > 0.0;
	}

	private static double horizontalPenetration(NodeBox a, NodeBox b,
			double gap) {
		NodeBox left = a.centerX() <= b.centerX() ? a : b;
		NodeBox right = left == a ? b : a;
		return left.right() + gap - right.left();
	}

	private static double verticalPenetration(NodeBox a, NodeBox b, double gap) {
		NodeBox upper = a.centerY() <= b.centerY() ? a : b;
		NodeBox lower = upper == a ? b : a;
		return upper.bottom() + gap - lower.top();
	}

	private static void applyRepulsion(NodeBox a, NodeBox b, double gap,
			double horizontalNudgePx) {
		if (a.fixed && b.fixed) {
			return;
		}
		double penX = horizontalPenetration(a, b, gap);
		double penY = verticalPenetration(a, b, gap);
		if (penX <= 0.0 || penY <= 0.0) {
			return;
		}
		// Prefer horizontal separation slightly (longer edges) when comparable.
		if (penX <= penY * 1.2) {
			applyHorizontal(a, b, penX);
		} else {
			applyVertical(a, b, penY);
			// Add a small horizontal nudge so force also acts along x-axis.
			double maxNudge = Math.max(0.0, horizontalNudgePx);
			double nudge = Math.min(penY * 1.4, maxNudge);
			applyHorizontalNudge(a, b, nudge);
		}
	}

	private static void applyHorizontal(NodeBox a, NodeBox b, double pen) {
		NodeBox left = a.centerX() <= b.centerX() ? a : b;
		NodeBox right = left == a ? b : a;
		double moveLeft;
		double moveRight;
		if (left.fixed) {
			moveLeft = 0.0;
			moveRight = pen;
		} else if (right.fixed) {
			moveLeft = pen;
			moveRight = 0.0;
		} else {
			moveLeft = pen / 2.0;
			moveRight = pen / 2.0;
		}
		left.dx -= moveLeft;
		right.dx += moveRight;
	}

	private static void applyHorizontalNudge(NodeBox a, NodeBox b, double amount) {
		if (a.fixed && b.fixed) {
			return;
		}
		NodeBox left = a.centerX() <= b.centerX() ? a : b;
		NodeBox right = left == a ? b : a;
		double moveLeft;
		double moveRight;
		if (left.fixed) {
			moveLeft = 0.0;
			moveRight = amount;
		} else if (right.fixed) {
			moveLeft = amount;
			moveRight = 0.0;
		} else {
			moveLeft = amount / 2.0;
			moveRight = amount / 2.0;
		}
		left.dx -= moveLeft;
		right.dx += moveRight;
	}

	private static void applyVertical(NodeBox a, NodeBox b, double pen) {
		NodeBox upper = a.centerY() <= b.centerY() ? a : b;
		NodeBox lower = upper == a ? b : a;
		double moveUpper;
		double moveLower;
		if (upper.fixed) {
			moveUpper = 0.0;
			moveLower = pen;
		} else if (lower.fixed) {
			moveUpper = pen;
			moveLower = 0.0;
		} else {
			moveUpper = pen / 2.0;
			moveLower = pen / 2.0;
		}
		upper.dy -= moveUpper;
		lower.dy += moveLower;
	}
}
