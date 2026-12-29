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

package org.geogebra.common.geogebra3D.euclidian3D.openGL;

import org.geogebra.common.kernel.matrix.Coords;

/**
 * Class for "completing task" cursor
 *
 * @author ggb3D
 *
 */
public class PlotterCompletingCursor {

	public static final float START_DRAW = 0.5f;
	public static final float END_DRAW = 2f;

	private static final float coeff = 30f;
	private static final float coeffCircle = 1.25f;
	private static final float coeffCompleting = 1.25f;
	private static final float r = 0.25f;
	private static final float g = 0.25f;
	private static final float b = 0.25f;
	private static final float a = 0.5f;
	/** line width */
	public static final double WIDTH = 10;

	private int index;
	private final int indexCircle;
	private final int indexCircleOut;

	private final Manager manager;

	private static final float[] u;
	private static final float[] v;

	private static final int longitude = 32;
	private final Coords p = new Coords(3);

	static {
		float dt = (float) 1 / longitude;
		float da = (float) (Math.PI * dt / 2);
		u = new float[longitude + 1];
		v = new float[longitude + 1];
		for (int i = 0; i <= longitude; i++) {
			u[i] = (float) Math.cos(i * da) * coeff;
			v[i] = (float) Math.sin(i * da) * coeff;
		}
	}

	/**
	 * common constructor
	 *
	 * @param manager
	 *            geometry manager
	 */
	public PlotterCompletingCursor(Manager manager) {

		this.manager = manager;

		// index for completing part
		index = -1;

		// circle
		indexCircle = manager.startNewList(-1, true);
		manager.startGeometry(Manager.Type.TRIANGLE_STRIP);
		manager.setDummyTexture();
		for (int i = 0; i < longitude; i++) {
			vertexStrip(u[i], v[i], coeffCircle);
		}
		for (int i = 0; i < longitude; i++) {
			vertexStrip(-v[i], u[i], coeffCircle);
		}
		for (int i = 0; i < longitude; i++) {
			vertexStrip(-u[i], -v[i], coeffCircle);
		}
		for (int i = 0; i <= longitude; i++) {
			vertexStrip(v[i], -u[i], coeffCircle);
		}
		manager.endGeometry();
		manager.endList();

		// circle out
		indexCircleOut = manager.startNewList(-1, true);
		manager.startGeometry(Manager.Type.TRIANGLE_STRIP);
		manager.setDummyTexture();
		for (int i = 0; i < longitude; i++) {
			vertexFan(u[i], v[i], coeffCircle);
		}
		for (int i = 0; i < longitude; i++) {
			vertexFan(-v[i], u[i], coeffCircle);
		}
		for (int i = 0; i < longitude; i++) {
			vertexFan(-u[i], -v[i], coeffCircle);
		}
		for (int i = 0; i <= longitude; i++) {
			vertexFan(v[i], -u[i], coeffCircle);
		}
		manager.endGeometry();
		manager.endList();
	}

	private void vertexStrip(float u1, float v1, float c) {
		p.setX(u1);
		p.setY(v1);
		manager.vertex(p);
		p.setX(u1 * c);
		p.setY(v1 * c);
		manager.vertex(p);
	}

	private void vertexFan(float u1, float v1, float c) {
		p.setX(0);
		p.setY(0);
		manager.vertex(p);
		p.setX(u1 * c);
		p.setY(v1 * c);
		manager.vertex(p);
	}

	private void vertexStripOrFan(float u1, float v1, float c, boolean out) {
		if (out) {
			vertexFan(u1, v1, c);
		} else {
			vertexStrip(u1, v1, c);
		}
	}

	// ////////////////////////////////
	// INDEX
	// ////////////////////////////////

	private void startGeometry() {
		manager.startGeometry(Manager.Type.TRIANGLE_STRIP);
		manager.setDummyTexture();
		manager.color(r, g, b, a);
	}

	private void endGeometry() {
		manager.endGeometry();
	}

	/**
	 * @param out
	 *            whether to draw circle out or circle
	 */
	public void drawCircle(boolean out) {
		manager.color(0.5f, 0.5f, 0.5f, 0.5f);
		if (out) {
			manager.draw(indexCircleOut);
		} else {
			manager.draw(indexCircle);
		}
	}

	/**
	 * @param value
	 *            value
	 * @param out
	 *            out
	 */
	public void drawCompleting(double value, boolean out) {

		if (value <= 0f) {
			return;
		}

		int l = value > 1f ? longitude : (int) (longitude * value);

		index = manager.startNewList(index, true);

		// right up
		startGeometry();
		for (int i = 0; i <= l; i++) {
			vertexStripOrFan(u[i], v[i], coeffCompleting, out);
		}
		endGeometry();

		// left down
		startGeometry();
		for (int i = 0; i <= l; i++) {
			vertexStripOrFan(-u[i], -v[i], coeffCompleting, out);
		}
		endGeometry();

		// left up
		startGeometry();
		for (int i = 0; i <= l; i++) {
			vertexStripOrFan(-v[i], u[i], coeffCompleting, out);
		}
		endGeometry();

		// right down
		startGeometry();
		for (int i = 0; i <= l; i++) {
			vertexStripOrFan(v[i], -u[i], coeffCompleting, out);
		}
		endGeometry();

		manager.endList();

		// draw it
		manager.draw(index);
	}
}
