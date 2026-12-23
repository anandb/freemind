/*
 * FreeMind - A Program for creating and viewing Mindmaps
 * Copyright (C) 2000-2026 Joerg Mueller, Daniel Polansky, Christian Foltin,
 * Dimitri Polivaev and others.
 *
 * See COPYING for Details
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * as published by the Free Software Foundation; either version 2
 * of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 59 Temple Place - Suite 330, Boston, MA  02111-1307, USA.
 */
package accessories.plugins;

import java.awt.EventQueue;
import java.awt.Point;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Logger;

import accessories.plugins.ForceDirectedNodeDistributor.NodeBox;
import freemind.extensions.HookRegistration;
import freemind.main.Tools;
import freemind.modes.MindMap;
import freemind.modes.MindMapNode;
import freemind.modes.ModeController;
import freemind.modes.mindmapmode.MindMapController;
import freemind.modes.mindmapmode.hooks.PermanentMindMapNodeHookAdapter;
import freemind.view.mindmapview.MapView;
import freemind.view.mindmapview.NodeView;

/**
 * Continuously distributes sibling node subtrees using a force-directed
 * repulsion pass so node bounds do not intersect and remain spaced apart.
 * Registered as a permanent root hook (toggleable).
 */
public class ForceDirectedLayout extends PermanentMindMapNodeHookAdapter {

	private static final int MIN_GAP_PX = 8;
	private static final int MIN_HORIZONTAL_NUDGE_PX = 10;
	private static final int MAX_ITERATIONS = 80;
	private static final double EPSILON = 0.5;
	private static final Logger LOGGER = Logger
			.getLogger(ForceDirectedLayout.class.getName());

	private boolean applying = false;
	private boolean pending = false;

	public static class Registration implements HookRegistration {
		public Registration(ModeController controller, MindMap map) {
		}

		public void register() {
		}

		public void deRegister() {
		}
	}

	public void invoke(MindMapNode node) {
		super.invoke(node);
		scheduleDistribute();
	}

	public void onAddChildren(MindMapNode addedChild) {
		super.onAddChildren(addedChild);
		scheduleDistribute();
	}

	public void onUpdateChildrenHook(MindMapNode updatedNode) {
		super.onUpdateChildrenHook(updatedNode);
		scheduleDistribute();
	}

	public void onUpdateNodeHook() {
		super.onUpdateNodeHook();
		scheduleDistribute();
	}

	public void onRemoveChildren(MindMapNode oldChildNode, MindMapNode oldDad) {
		super.onRemoveChildren(oldChildNode, oldDad);
		scheduleDistribute();
	}

	private int getIntProperty(String key, int defaultValue) {
		try {
			String value = getMindMapController().getFrame().getProperty(key);
			if (value != null) {
				return Integer.parseInt(value.trim());
			}
		} catch (Throwable t) {
			// fall through
		}
		return defaultValue;
	}

	private void scheduleDistribute() {
		if (applying || pending) {
			return;
		}
		final MindMapController controller;
		try {
			controller = getMindMapController();
		} catch (Throwable t) {
			return;
		}
		if (controller == null || controller.getView() == null) {
			return;
		}
		pending = true;
		EventQueue.invokeLater(new Runnable() {
			public void run() {
				pending = false;
				distributeNow();
			}
		});
	}

	private void distributeNow() {
		if (applying) {
			return;
		}
		final MindMapController controller;
		try {
			controller = getMindMapController();
		} catch (Throwable t) {
			return;
		}
		if (controller == null) {
			return;
		}
		final MapView view = controller.getView();
		if (view == null || view.getRoot() == null) {
			return;
		}
		try {
			if (!view.isValid()) {
				view.validate();
			}
			NodeView root = view.getRoot();
			if (root != null && !root.isValid()) {
				root.validate();
			}
		} catch (Throwable t) {
			// Best effort: continue with current bounds.
		}
		applying = true;
		boolean changed = false;
		try {
			changed = distributeSubtree(view, view.getRoot());
		} catch (Throwable t) {
			LOGGER.fine("ForceDirectedLayout skipped: " + t.getMessage());
		} finally {
			applying = false;
		}
		if (changed) {
			scheduleDistribute();
		}
	}

	private boolean distributeSubtree(MapView view, NodeView parent) {
		MindMapNode parentModel = parent.getModel();
		if (!parentModel.isVisible() || parentModel.isFolded()) {
			return false;
		}
		List<NodeView> left = new ArrayList<NodeView>();
		List<NodeView> right = new ArrayList<NodeView>();
		for (Iterator<NodeView> it = parent.getChildrenViews().iterator(); it
				.hasNext();) {
			NodeView child = it.next();
			if (!child.getModel().isVisible()) {
				continue;
			}
			if (child.isLeft()) {
				left.add(child);
			} else {
				right.add(child);
			}
		}
		boolean changed = distributeSide(view, left);
		changed = distributeSide(view, right) || changed;
		// Recurse into children so deeper sibling groups are also distributed.
		for (Iterator<NodeView> it = parent.getChildrenViews().iterator(); it
				.hasNext();) {
			changed = distributeSubtree(view, it.next()) || changed;
		}
		return changed;
	}

	private boolean distributeSide(MapView view, List<NodeView> siblings) {
		if (siblings.size() < 2) {
			return false;
		}
		List<NodeView> targets = new ArrayList<NodeView>(siblings.size());
		List<NodeBox> boxes = new ArrayList<NodeBox>(siblings.size());
		// NodeView.SPACE_AROUND is package-private (50px); mirror it here.
		double inset = view.getZoomed(50);
		for (int i = 0; i < siblings.size(); i++) {
			NodeView nv = siblings.get(i);
			Point loc = new Point(0, 0);
			Tools.convertPointToAncestor(nv, loc, view);
			double w = nv.getWidth() - 2 * inset;
			double h = nv.getHeight() - 2 * inset;
			if (w <= 0 || h <= 0) {
				continue;
			}
			double x = loc.x + inset;
			double y = loc.y + inset;
			targets.add(nv);
			boxes.add(new NodeBox(String.valueOf(targets.size() - 1), x, y, w, h, y, false));
		}
		if (boxes.size() < 2) {
			return false;
		}
		int verticalGapPx = getIntProperty("force_directed_vertical_gap", MIN_GAP_PX);
		int horizontalNudgePx = getIntProperty("force_directed_horizontal_nudge",
				MIN_HORIZONTAL_NUDGE_PX);
		double minGap = view.getZoomed(Math.max(0, verticalGapPx));
		double horizontalNudge = view.getZoomed(Math.max(0, horizontalNudgePx));
		ForceDirectedNodeDistributor.distribute(boxes, minGap, MAX_ITERATIONS,
				horizontalNudge);
		boolean changed = false;
		for (int i = 0; i < boxes.size(); i++) {
			NodeBox box = boxes.get(i);
			if (Math.abs(box.dy) < EPSILON && Math.abs(box.dx) < EPSILON) {
				continue;
			}
			NodeView nv = targets.get(i);
			MindMapNode model = nv.getModel();
			boolean nodeChanged = false;
			if (Math.abs(box.dy) >= EPSILON) {
				int newShiftY = model.getShiftY() + (int) Math.round(box.dy);
				if (newShiftY != model.getShiftY()) {
					model.setShiftY(newShiftY);
					nodeChanged = true;
				}
			}
			if (Math.abs(box.dx) >= EPSILON) {
				int hGapDelta = nv.isLeft() ? -(int) Math.round(box.dx)
						: (int) Math.round(box.dx);
				int newHGap = Math.max(0, model.getHGap() + hGapDelta);
				if (newHGap != model.getHGap()) {
					model.setHGap(newHGap);
					nodeChanged = true;
				}
			}
			if (nodeChanged) {
				getMindMapController().nodeChanged(model);
				changed = true;
			}
		}
		return changed;
	}
}
