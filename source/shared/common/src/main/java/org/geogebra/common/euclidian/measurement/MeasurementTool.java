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

import java.util.List;

import org.geogebra.common.awt.GPoint2D;
import org.geogebra.common.euclidian.EuclidianView;
import org.geogebra.common.euclidian.draw.DrawImageResizable;
import org.geogebra.common.kernel.geos.GeoImage;

/**
 * Class to represent a measurement tool, like rulers or different types of protractors.
 */
public final class MeasurementTool {
	private final double[] weights;
	private final PenTransformer transformer;
	private GeoImage image;
	private final MeasurementToolId id;
	private final String fileName;

	private final CreateToolImage toolImageFactory;
	private boolean imageReady;
	private int refreshCount;
	private boolean pinned = true;
	private MeasurementToolSizeMode sizeMode = MeasurementToolSizeMode.FLEXIBLE;

	/**
	 *
	 * @param id of the tool.
	 * @param fileName of the tool image.
	 * @param rotCenterRatioX the x-position of the rotation point as ratio of the image height
	 * @param rotCenterRatioY the y-position of the rotation point as ratio of the image height
	 */
	public MeasurementTool(
			MeasurementToolId id,
			String fileName,
			double rotCenterRatioX,
			double rotCenterRatioY,
			CreateToolImage toolImageFactory,
			PenTransformer transformer) {
		this.id = id;
		this.fileName = fileName;
		weights = new double[] {
			rotCenterRatioY - rotCenterRatioX, rotCenterRatioX, 1 - rotCenterRatioY,
		};
		this.transformer = transformer;
		this.toolImageFactory = toolImageFactory;
	}

	/**
	 *
	 * @return the image of the measurement tool.
	 */
	public GeoImage getImage() {
		return image;
	}

	/**
	 * Removes the image of the tool from Construction.
	 */
	public void remove() {
		if (image == null) {
			return;
		}
		image.remove();
	}

	/**
	 *
	 * @return the id of the measurement tool.
	 */
	public MeasurementToolId getId() {
		return id;
	}

	/**
	 * Creates a new image for the tool.
	 * @param onImageLoaded called once the new image is loaded
	 */
	void refresh(Runnable onImageLoaded) {
		imageReady = false;
		int request = ++refreshCount;
		image = toolImageFactory.create(id.getMode(), fileName, loadedImage -> {
			// ignore images of earlier refreshes that finished loading late
			if (request == refreshCount) {
				image = loadedImage;
				imageReady = true;
				onImageLoaded.run();
			}
		});
	}

	/**
	 * @return Whether the current image is loaded and placed
	 */
	boolean isImageReady() {
		return imageReady;
	}

	/**
	 * @return Whether the tool is anchored to the canvas
	 */
	public boolean isPinned() {
		return pinned;
	}

	/**
	 * @param pinned Whether the tool is pinned
	 */
	void setPinned(boolean pinned) {
		this.pinned = pinned;
	}

	/**
	 * @return The size mode of the tool
	 */
	public MeasurementToolSizeMode getSizeMode() {
		return sizeMode;
	}

	/**
	 * @param sizeMode The {@link MeasurementToolSizeMode} to apply
	 */
	void setSizeMode(MeasurementToolSizeMode sizeMode) {
		this.sizeMode = sizeMode;
	}

	/**
	 * Calculates and gives back the rotation center of the tool.
	 * @param view {@link EuclidianView}
	 * @return the rotation center of the measurement tool.
	 */
	public GPoint2D getRotationCenter(EuclidianView view) {
		List<GPoint2D> points = getProtractorPoints(view);
		if (points == null || points.size() < 3) {
			return new GPoint2D(0, 0);
		}

		GPoint2D p0 = points.get(0);
		GPoint2D p1 = points.get(1);
		GPoint2D p2 = points.get(2);

		return new GPoint2D(getRotatedCoord(p0.x, p1.x, p2.x), getRotatedCoord(p0.y, p1.y, p2.y));
	}

	private List<GPoint2D> getProtractorPoints(EuclidianView view) {
		DrawImageResizable drawable = (DrawImageResizable) view.getDrawableFor(image);
		return drawable != null ? drawable.toPoints() : null;
	}

	private double getRotatedCoord(double v0, double v1, double v2) {
		return v0 * weights[0] + v1 * weights[1] + v2 * weights[2];
	}

	/**
	 *
	 * @return {@link PenTransformer}
	 */
	public PenTransformer getTransformer() {
		return transformer;
	}

	@Override
	public String toString() {
		return id.toString();
	}
}
