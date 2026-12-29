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

package org.geogebra.common.geogebra3D.euclidian3D.animator;

import java.util.LinkedList;

import org.geogebra.common.euclidian.MoveMode;
import org.geogebra.common.geogebra3D.euclidian3D.EuclidianController3D;
import org.geogebra.common.geogebra3D.euclidian3D.EuclidianView3D;
import org.geogebra.common.kernel.kernelND.GeoPointND;
import org.geogebra.common.util.debug.Log;

/**
 * Animator for 3D view
 *
 */
public class EuclidianView3DAnimator {

	/** Animation type */
	public enum AnimationType {
		OFF,
		ANIMATED_SCALE,
		CONTINUE_ROTATION,
		ROTATION,
		ROTATION_NO_ANIMATION,

		TRANSLATION,
		SCREEN_TRANSLATE_AND_SCALE,
		MOUSE_MOVE,
		AXIS_SCALE
	}

	private static final double ROTATION_CONTINUE_MAX_DELAY = 200;
	private static final double ROTATION_CONTINUE_MIN_ROT_SPEED = 0.01;

	private final EuclidianView3D view3D;
	private final LinkedList<EuclidianView3DAnimation> animationList;
	private EuclidianView3DAnimation animation;
	private final EuclidianView3DAnimationMouseMove animationMouse;
	private final EuclidianView3DAnimationAxisScale animationAxis;
	private final EuclidianView3DAnimationScreenScale animationScreenScale;
	private final EuclidianView3DAnimationScale animationScale;

	/**
	 *
	 * @param view3D
	 *            3D view
	 */
	public EuclidianView3DAnimator(EuclidianView3D view3D) {
		this.view3D = view3D;
		animationList = new LinkedList<>();
		animationMouse = new EuclidianView3DAnimationMouseMove(view3D, this);
		animationAxis = new EuclidianView3DAnimationAxisScale(view3D, this);
		animationScreenScale = new EuclidianView3DAnimationScreenScale(view3D, this);
		animationScale = new EuclidianView3DAnimationScale(view3D, this);
	}

	/**
	 * Store values before animation
	 */
	public void rememberOrigins() {
		animationMouse.rememberOrigins();
		animationAxis.rememberOrigins();
		animationScreenScale.rememberOrigins();
		stopAnimation();
	}

	/**
	 *
	 * @param x translation in x
	 * @param y translation in y
	 * @param z translation in z
	 * @param newScale new scale
	 * @param steps animation steps
	 */
	public void setAnimatedCoordSystem(double x, double y, double z, double newScale, int steps) {
		addAnimation(
				new EuclidianView3DAnimationScaleTranslate(view3D, this, x, y, z, newScale, steps));
	}

	/**
	 * @param newScale new scale
	 */
	public synchronized void setAnimatedCoordSystem(double newScale) {
		stopAnimation();
		animation = animationScale;
		animationScale.set(newScale);
	}

	/**
	 * sets a continued animation for rotation if delay is too long, no animation if
	 * speed is too small, no animation
	 *
	 * @param delay
	 *            delay since last drag
	 * @param rotSpeed
	 *            speed of rotation
	 */
	public void setRotContinueAnimation(double delay, double rotSpeed) {

		if (Double.isNaN(rotSpeed)) {
			Log.error("NaN values for setRotContinueAnimation");
			stopAnimation();
			return;
		}

		// if last drag occurred more than 200ms ago, then no animation
		if (delay > ROTATION_CONTINUE_MAX_DELAY) {
			return;
		}

		// if speed is too small, no animation
		if (Math.abs(rotSpeed)
				< ROTATION_CONTINUE_MIN_ROT_SPEED
						* view3D
								.getApplication()
								.getFactorFor(((EuclidianController3D) view3D.getEuclidianController())
										.getRotationSpeedHandler()
										.getPointerEventType())) {
			stopAnimation();
			return;
		}

		addAnimation(new EuclidianView3DAnimationContinueRotation(view3D, this, delay, rotSpeed));
	}

	/**
	 * Sets coordinate system from mouse move
	 *
	 * @param dx
	 *            delta x
	 * @param dy
	 *            delta y
	 * @param mode
	 *            mouse move mode
	 */
	public synchronized void setCoordSystemFromMouseMove(int dx, int dy, MoveMode mode) {
		animation = animationMouse;
		animationMouse.set(dx, dy, mode);
	}

	/**
	 * @param factor
	 *            scale factor
	 * @param scaleOld
	 *            old scale
	 * @param mode
	 *            scale mode
	 */
	public final synchronized void setCoordSystemFromAxisScale(
			double factor, double scaleOld, MoveMode mode) {
		animation = animationAxis;
		animationAxis.set(factor, scaleOld, mode);
	}

	/**
	 * rotate to new angles
	 *
	 * @param aN
	 *            new Oz angle
	 * @param bN
	 *            new xOy angle
	 * @param checkSameValues
	 *            toggle orientation if same values
	 * @param animated
	 *            if animated
	 * @param storeUndo
	 *            if undo will be stored at the end
	 */
	public void setRotAnimation(
			double aN, double bN, boolean checkSameValues, boolean animated, boolean storeUndo) {

		if (Double.isNaN(aN) || Double.isNaN(bN)) {
			Log.error("NaN values for setRotAnimation");
			return;
		}

		if (animated) {
			addAnimation(
					new EuclidianView3DAnimationRotation(view3D, this, aN, bN, checkSameValues, storeUndo));
		} else {
			addAnimation(new EuclidianView3DAnimationRotationOneStep(
					view3D, this, aN, bN, checkSameValues, storeUndo));
		}
	}

	/**
	 * Zooms
	 *
	 * @param zoomFactor
	 *            zoom factor
	 */
	public void zoom(double zoomFactor) {
		addAnimation(new EuclidianView3DAnimationZoom(view3D, this, zoomFactor));
	}

	/**
	 * zoom y &amp; z axes ratio regarding x axis
	 *
	 * @param zoomFactorY zoom factor (y over x)
	 * @param zoomFactorZ zoom factor (z over x)
	 */
	public void zoomAxesRatio(double zoomFactorY, double zoomFactorZ) {
		addAnimation(new EuclidianView3DAnimationAxesRatio(view3D, this, zoomFactorY, zoomFactorZ));
	}

	/**
	 *
	 * @param point
	 *            point to center the view about
	 */
	public void centerView(GeoPointND point) {
		addAnimation(new EuclidianView3DAnimationCenter(view3D, this, point.getInhomCoordsInD3()));
	}

	/**
	 * animate the view for changing scale, orientation, etc.
	 */
	public synchronized void animate() {
		if (animation != null && (view3D.isZoomable() || animation.animationAllowed())) {
			animation.animate();
		}
	}

	/**
	 * @param dx
	 *            translation in screen coordinates
	 * @param dy
	 *            translation in screen coordinates
	 * @param scaleFactor
	 *            scale factor
	 */
	public synchronized void screenTranslateAndScale(double dx, double dy, double scaleFactor) {
		animationScreenScale.set(dx, dy, scaleFactor);
		animation = animationScreenScale;
	}

	/**
	 * stop screen translate and scale
	 */
	public void stopScreenTranslateAndScale() {
		if (getAnimationType() == AnimationType.SCREEN_TRANSLATE_AND_SCALE) {
			stopAnimation();
		}
	}

	/**
	 * stops the animations
	 */
	public synchronized void stopAnimation() {
		if (getAnimationType() != AnimationType.OFF) {
			view3D.getEuclidianController().onCoordSystemChanged();
		}
		animation = null;
		animationList.clear();
	}

	/**
	 * ends the current animation
	 */
	synchronized void endAnimation() {
		view3D.getEuclidianController().onCoordSystemChanged();
		animation = animationList.poll();
		if (animation != null) {
			animation.setupForStart();
		}
	}

	/**
	 *
	 * @return animation type
	 */
	public synchronized AnimationType getAnimationType() {
		if (animation != null) {
			return animation.getType();
		}
		return AnimationType.OFF;
	}

	private synchronized void addAnimation(EuclidianView3DAnimation anim) {
		if (animation == null || animation.getType() == AnimationType.CONTINUE_ROTATION) {
			animation = anim;
			animation.setupForStart();
		} else {
			animationList.add(anim);
		}
	}
}
