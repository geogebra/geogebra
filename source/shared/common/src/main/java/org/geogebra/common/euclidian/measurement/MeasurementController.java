/*
 * GeoGebra - Dynamic Mathematics for Everyone
 * Copyright (c) GeoGebra GmbH, Altenbergerstr. 69, 4040 Linz, Austria
 * https://www.geogebra.org
 *
 * This file is licensed by GeoGebra GmbH under the EUPL 1.2 licence and
 * may be used under the EUPL 1.2 in compatible projects (see Article 5
 * and the Appendix of EUPL 1.2 for details).
 * You may obtain a copy of the licence at:
 * https://interoperable-europe.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Note: The overall GeoGebra software package is free to use for
 * non-commercial purposes only.
 * See https://www.geogebra.org/license for full licensing details
 */

package org.geogebra.common.euclidian.measurement;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.geogebra.common.awt.GPoint2D;
import org.geogebra.common.euclidian.DrawableND;
import org.geogebra.common.euclidian.EuclidianView;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoImage;
import org.geogebra.common.util.DoubleUtil;
import org.geogebra.common.util.MulticastEvent;
import org.jspecify.annotations.Nullable;

/**
 * Class to handle the various measurement tools.
 */
public final class MeasurementController {
	private final CreateToolImage toolImageFactory;
	private final Supplier<@Nullable EuclidianView> viewSupplier;
	private final Map<Integer, MeasurementTool> tools = new HashMap<>();
	private final MulticastEvent<Integer> listeners = new MulticastEvent<>();
	private int selectedMode = -1;
	private @Nullable ViewTransform lastViewTransform;

	/**
	 *
	 * @param toolImageFactory interface to create the image of the tool.
	 * @param viewSupplier supplies the view the tools are shown in
	 */
	public MeasurementController(
			CreateToolImage toolImageFactory, Supplier<@Nullable EuclidianView> viewSupplier) {
		this.toolImageFactory = toolImageFactory;
		this.viewSupplier = viewSupplier;
		addTool(MeasurementToolId.RULER, "Ruler.svg", 25.5 / 1051, 1);
		addTool(MeasurementToolId.PROTRACTOR, "Protractor.svg", 0.5, 1 - (278.86 / 296));
		addTool(MeasurementToolId.TRIANGLE_PROTRACTOR, "TriangleProtractor.svg", 0.5, 0.0);
	}

	private void addTool(
			MeasurementToolId id, String fileName, double rotCenterRatioX, double rotCenterRatioY) {
		add(new MeasurementTool(
				id, fileName, rotCenterRatioX, rotCenterRatioY, toolImageFactory, createTransformer(id)));
	}

	private PenTransformer createTransformer(MeasurementToolId id) {
		List<MeasurementToolEdge> edges = id.getEdges();
		return edges != null ? new MeasurementToolTransformer(this, edges) : NullPenTransformer.get();
	}

	private void add(MeasurementTool tool) {
		tools.put(tool.getId().getMode(), tool);
	}

	/**
	 *
	 * @return the image of the currently active measurement tool if any.
	 */
	public GeoImage getActiveToolImage() {
		return hasSelectedTool() ? activeTool().getImage() : null;
	}

	/**
	 *
	 * @return if there is a selected measurement tool.
	 */
	public boolean hasSelectedTool() {
		return selectedMode > 0;
	}

	/**
	 *
	 * @return the currently active measurement tool if any.
	 */
	public MeasurementTool activeTool() {
		return tools.get(selectedMode);
	}

	/**
	 * Shows/hides the measurement tool specified by the mode.
	 * @param mode of the measurement tool
	 */
	public void toggleActiveTool(int mode) {
		if (mode == selectedMode) {
			unselect();
		} else {
			if (tools.containsKey(mode)) {
				selectTool(mode);
				refreshTool();
			}
		}
	}

	/**
	 * Hides the active measurement tool.
	 */
	public void unselect() {
		MeasurementTool tool = activeTool();
		if (tool != null) {
			tool.remove();
		}
		selectTool(-1);
	}

	private void refreshTool() {
		MeasurementTool tool = activeTool();
		tool.refresh(() -> onToolImageReady(tool));
	}

	private void onToolImageReady(MeasurementTool tool) {
		EuclidianView view = viewSupplier.get();
		if (view == null) {
			return;
		}
		GeoImage image = tool.getImage();
		boolean matchScale =
				hasSizeModes(tool) && tool.getSizeMode() == MeasurementToolSizeMode.MATCH_SCALE;
		if (matchScale) {
			double scale = MeasurementToolLayout.getCanvasScale(view);
			image.setSize(image.getTotalWidth(view) * scale, image.getTotalHeight(view) * scale);
		}
		MeasurementToolLayout.placeAtDefaultPosition(image, tool.getId(), view);
		if (matchScale) {
			alignToGrid(tool, view);
		}
		update(image, view);
		lastViewTransform = ViewTransform.of(view);
	}

	/**
	 * Updates the image and its drawable.
	 */
	private static void update(GeoImage image, EuclidianView view) {
		image.updateRepaint();
		DrawableND drawable = view.getDrawableFor(image);
		if (drawable != null) {
			drawable.update();
		}
	}

	/**
	 * Keeps an unpinned active tool at its on-screen position; to be called after
	 * the coordinate system of the view changed (pan, zoom). When zooming, an unpinned tool
	 * in {@link MeasurementToolSizeMode#MATCH_SCALE} follows the canvas like a pinned one,
	 * so it keeps matching the canvas scale and stays on its grid lines.
	 */
	public void onCoordSystemChanged() {
		MeasurementTool tool = activeTool();
		EuclidianView view = viewSupplier.get();
		if (tool == null || !tool.isImageReady() || view == null) {
			return;
		}
		ViewTransform before = lastViewTransform;
		if (before != null
				&& hasSizeModes(tool)
				&& !tool.isPinned()
				&& !isMatchScaleZoom(tool, before, view)) {
			MeasurementToolLayout.keepOnScreen(tool.getImage(), before, view);
			tool.getImage().update();
		}
		lastViewTransform = ViewTransform.of(view);
	}

	private static boolean isMatchScaleZoom(
			MeasurementTool tool, ViewTransform before, EuclidianView view) {
		return tool.getSizeMode() == MeasurementToolSizeMode.MATCH_SCALE
				&& !DoubleUtil.isEqual(before.xscale(), view.getXscale());
	}

	/**
	 * @param geo element
	 * @return Whether the element is the image of the active tool and that tool
	 * supports pinning and size modes
	 */
	public boolean isToolImageWithSizeModes(@Nullable GeoElement geo) {
		MeasurementTool tool = activeTool();
		return geo != null && hasSizeModes(tool) && geo == tool.getImage();
	}

	/**
	 * @return Whether the active tool is pinned to the canvas
	 */
	public boolean isActiveToolPinned() {
		MeasurementTool tool = activeTool();
		return tool == null || tool.isPinned();
	}

	/**
	 * Pins the active tool to the canvas or unpins it. Takes effect on the next pan or zoom.
	 * @param pinned Whether the tool should be pinned
	 */
	public void setActiveToolPinned(boolean pinned) {
		MeasurementTool tool = activeTool();
		if (hasSizeModes(tool)) {
			tool.setPinned(pinned);
		}
	}

	/**
	 * @return The size mode of the active tool
	 */
	public MeasurementToolSizeMode getActiveToolSizeMode() {
		MeasurementTool tool = activeTool();
		return tool == null ? MeasurementToolSizeMode.FLEXIBLE : tool.getSizeMode();
	}

	/**
	 * Sets the size mode of the active tool and resizes it accordingly, keeping the center
	 * of its frame and its rotation. Selecting {@link MeasurementToolSizeMode#FLEXIBLE}
	 * again resets the size to fit-to-screen.
	 * @param sizeMode size mode
	 */
	public void setActiveToolSizeMode(MeasurementToolSizeMode sizeMode) {
		MeasurementTool tool = activeTool();
		EuclidianView view = viewSupplier.get();
		if (!hasSizeModes(tool) || !tool.isImageReady() || view == null) {
			return;
		}
		tool.setSizeMode(sizeMode);
		GeoImage image = tool.getImage();
		double fitToScreenWidth = image.getTotalWidth(view);
		double targetWidth = sizeMode == MeasurementToolSizeMode.MATCH_SCALE
				? fitToScreenWidth * MeasurementToolLayout.getCanvasScale(view)
				: fitToScreenWidth;
		MeasurementToolLayout.scaleAroundCenter(
				image, targetWidth / MeasurementToolLayout.getScreenWidth(image, view));
		if (sizeMode == MeasurementToolSizeMode.MATCH_SCALE) {
			alignToGrid(tool, view);
		}
		update(image, view);
	}

	/**
	 * Aligns the tool to the square grid if a square grid is shown.
	 */
	private static void alignToGrid(MeasurementTool tool, EuclidianView view) {
		double gridStep = MeasurementToolLayout.getSquareGridStep(view);
		if (!Double.isNaN(gridStep)) {
			MeasurementToolLayout.alignToGrid(tool.getImage(), view, gridStep);
		}
	}

	/**
	 * Called when an element is resized with a corner handle. If it is the image of the active
	 * tool, switches from {@link MeasurementToolSizeMode#MATCH_SCALE} to
	 * {@link MeasurementToolSizeMode#FLEXIBLE}, keeping the size.
	 * @param geo Resized element
	 */
	public void onToolResized(GeoElement geo) {
		if (isToolImageWithSizeModes(geo)) {
			activeTool().setSizeMode(MeasurementToolSizeMode.FLEXIBLE);
		}
	}

	private static boolean hasSizeModes(@Nullable MeasurementTool tool) {
		return tool != null && tool.getId().hasSizeModes();
	}

	/**
	 * Selects the measurement tool given by its id.
	 * @param mode of tool to select.
	 */
	public void selectTool(int mode) {
		this.selectedMode = mode;
		listeners.notifyListeners(mode);
	}

	/**
	 * Apply tool to a new point of penstroke: straight lines with ruler etc.
	 *
	 * @param view {@link EuclidianView}
	 * @param newPoint to transform by the tool.
	 * @param previewPoints the existing preview points of penstroke.
	 * @return whether transform happened
	 */
	public boolean applyTransformer(
			EuclidianView view, GPoint2D newPoint, List<GPoint2D> previewPoints) {
		PenTransformer transformer = getTransformer();
		transformer.reset(view, previewPoints);
		if (transformer.isActive() && previewPoints.size() > 1) {
			transformer.updatePreview(newPoint);
			return true;
		}
		return false;
	}

	private PenTransformer getTransformer() {
		MeasurementTool tool = activeTool();
		return tool != null ? tool.getTransformer() : NullPenTransformer.get();
	}

	/**
	 *
	 * @param geo to check if it is the active tool.
	 * @param view {@link EuclidianView}
	 *
	 * @return the rotation center of the active tool.
	 */
	public GPoint2D getActiveToolCenter(GeoElement geo, EuclidianView view) {
		MeasurementTool tool = activeTool();
		if (tool == null || geo != tool.getImage()) {
			return null;
		}

		return tool.getRotationCenter(view);
	}

	/**
	 * Removes tool specified by mode.
	 * @param mode of tool to remove
	 */
	public void removeTool(Integer mode) {
		MeasurementTool tool = tools.get(mode);
		GeoImage toolImage = tool != null ? tool.getImage() : null;
		if (toolImage != null) {
			toolImage.remove();
		}
		unselect();
	}

	String getToolName(int mode) {
		MeasurementTool tool = tools.get(mode);
		return tool != null ? tool.toString() : "";
	}

	/**
	 * @param measurementToolId tool ID
	 * @return measurement tool
	 */
	public MeasurementTool getTool(MeasurementToolId measurementToolId) {
		return tools.get(measurementToolId.getMode());
	}

	/**
	 * @param listener listener for active mode changes
	 */
	public void addListener(MulticastEvent.Listener<Integer> listener) {
		listeners.addListener(listener);
	}
}
