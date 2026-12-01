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

package org.geogebra.web.html5.euclidian;

import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import org.geogebra.common.awt.GPoint2D;
import org.geogebra.common.euclidian.EuclidianConstants;
import org.geogebra.common.euclidian.controller.TouchGestureArbiter;
import org.geogebra.common.euclidian.event.AbstractEvent;
import org.geogebra.common.euclidian.event.PointerEventType;
import org.geogebra.gwtutil.NavigatorUtil;
import org.geogebra.web.html5.event.HasOffsets;
import org.geogebra.web.html5.event.PointerEvent;
import org.geogebra.web.html5.util.CopyPasteW;
import org.geogebra.web.html5.util.GlobalHandlerRegistry;
import org.gwtproject.dom.client.Element;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import elemental2.dom.DomGlobal;
import elemental2.dom.HTMLElement;
import jsinterop.base.Js;

/**
 * Handles pointer events in Euclidian view
 *
 * @author Zbynek
 *
 */
public class PointerEventHandler {

	private final IsEuclidianController tc;
	private static Element pointerCapture;
	private final HasOffsets off;
	/* Used for converting event coordinates to canvas coordinates.*/
	private final PointerState converter;

	private @Nullable PointerState first;
	private @Nullable PointerState second;
	private @Nullable PointerState third;
	private double lastOutId;
	private @Nullable GPoint2D lastOutCoords;
	/* Finger touches that are not tracked as first, second or third pointer. */
	private final Set<Integer> gestureTouches = new HashSet<>();
	private @Nullable TouchGestureArbiter touchArbiter;

	/**
	 * Mutable representation of pointer events
	 */
	private final class PointerState {
		private double x;
		private double y;
		private final double id;
		private final String type;
		private final int button;

		private PointerState(elemental2.dom.PointerEvent e) {
			id = e.pointerId;
			type = e.pointerType;
			button = e.button;
			setCoords(e);
		}

		private PointerState(int id, String type) {
			this.id = id;
			this.type = type;
			this.button = 0;
		}

		private void setCoords(elemental2.dom.PointerEvent e) {
			x = e.offsetX / off.getZoomLevel();
			y = e.offsetY / off.getZoomLevel();
			if (e.target instanceof HTMLElement element) {
				HTMLElement parentElement = Js.uncheckedCast(element.parentElement);
				if (parentElement != null && parentElement.dataset.get("transformLabel") != null) {
					double[] coords = {x, y};
					off.getCanvasCoords(x, y, coords, parentElement.dataset.get("transformLabel"));
					x = coords[0];
					y = coords[1];
				}
			}
		}
	}

	/**
	 * @param tc
	 *            euclidian controller
	 * @param off
	 *            offset provider
	 */
	public PointerEventHandler(IsEuclidianController tc, @NonNull HasOffsets off) {
		this.tc = tc;
		this.off = off;
		this.converter = new PointerState(0, "");
	}

	/**
	 * Passes the decisions of the touch gesture arbiter on to the controller.
	 */
	private final class TouchGestureTarget implements TouchGestureArbiter.Target {

		@Override
		public int getStartDelay() {
			return tc.getTouchStartDelay();
		}

		@Override
		public void touchStart(@NonNull AbstractEvent event) {
			singleDown((PointerEvent) event);
		}

		@Override
		public void touchMove(@NonNull AbstractEvent event) {
			tc.onPointerEventMove((PointerEvent) event);
		}

		@Override
		public void touchEnd(@NonNull AbstractEvent event) {
			singleUp((PointerEvent) event);
		}

		@Override
		public void navigationStart(double x1, double y1, double x2, double y2) {
			tc.getLongTouchManager().cancelTimer();
			tc.touchNavigationStart(x1, y1, x2, y2);
		}

		@Override
		public void navigationMove(double x1, double y1, double x2, double y2) {
			tc.twoTouchMove(x1, y1, x2, y2);
		}

		@Override
		public void navigationEnd() {
			tc.touchNavigationEnd();
		}

		@Override
		public boolean lateTwoTouchStart(double x1, double y1, double x2, double y2) {
			if (!tc.keepsTwoTouchBehavior()) {
				return false;
			}
			tc.getLongTouchManager().cancelTimer();
			tc.twoTouchStart(x1, y1, x2, y2);
			return true;
		}

		@Override
		public void lateTwoTouchMove(double x1, double y1, double x2, double y2) {
			tc.twoTouchMove(x1, y1, x2, y2);
		}

		@Override
		public void lateTwoTouchEnd(@NonNull AbstractEvent lifted, @NonNull AbstractEvent remaining) {
			singleUp((PointerEvent) lifted);
		}
	}

	private static boolean isTouch(elemental2.dom.PointerEvent event) {
		return "touch".equals(event.pointerType);
	}

	private boolean isGestureTouch(elemental2.dom.PointerEvent event) {
		return gestureTouches.contains(event.pointerId);
	}

	private void onTouchDown(elemental2.dom.PointerEvent e, Element element) {
		if (e.isPrimary && !gestureTouches.isEmpty()) {
			// the first finger of a new touch: earlier fingers were lifted without an event
			gestureTouches.clear();
			cancelTouchGesture();
		}
		lastOutCoords = null;
		setCapture(element);
		// APPS-5639 In mobile Safari copy only works from pointerup: collect now & run later
		CopyPasteW.startCollectingCopyCalls();
		e.preventDefault();
		gestureTouches.add(e.pointerId);
		if (first != null || second != null) {
			// a mouse or pen is down: fingers and the palm are ignored
			return;
		}
		setPointerType(e, true);
		if (touchArbiter == null) {
			touchArbiter = new TouchGestureArbiter(new TouchGestureTarget());
		}
		touchArbiter.pointerDown(e.pointerId, convertEvent(e), false);
	}

	private void onTouchUp(elemental2.dom.PointerEvent event) {
		gestureTouches.remove(event.pointerId);
		if (touchArbiter != null) {
			touchArbiter.pointerUp(event.pointerId, convertEvent(event));
		}
		if (gestureTouches.isEmpty() && second == null && first == null) {
			setCapture(null);
		}
		setPointerType(event, false);
		CopyPasteW.stopCollectingCopyCalls();
	}

	private void onTouchCancel(elemental2.dom.PointerEvent event) {
		gestureTouches.remove(event.pointerId);
		if (touchArbiter != null) {
			touchArbiter.cancel();
		}
	}

	private void cancelTouchGesture() {
		if (touchArbiter != null && !touchArbiter.isIdle()) {
			touchArbiter.cancel();
		}
	}

	private void twoPointersDown(PointerState pointer1, PointerState pointer2) {
		tc.getLongTouchManager().cancelTimer();
		if (Objects.equals(pointer1.type, pointer2.type)) {
			tc.twoTouchStart(pointer1.x, pointer1.y, pointer2.x, pointer2.y);
		}
	}

	private void twoPointersMove(PointerState pointer1, PointerState pointer2) {
		if (Objects.equals(pointer1.type, pointer2.type)) {
			this.tc.twoTouchMove(pointer1.x, pointer1.y, pointer2.x, pointer2.y);
		}
	}

	private void singleDown(PointerEvent e) {
		tc.getOffsets().closePopups(e);
		tc.onPointerEventStart(e);
	}

	private static void adjust(PointerEvent event, elemental2.dom.PointerEvent nativeEvent) {
		event.setAlt(nativeEvent.altKey);
		event.setShift(nativeEvent.shiftKey);
		event.setControl(nativeEvent.ctrlKey);
		event.setButton(nativeEvent.button);
	}

	private void singleUp(PointerEvent e) {
		tc.getLongTouchManager().cancelTimer();
		tc.onPointerEventEnd(e);
	}

	private void setPointerType(elemental2.dom.PointerEvent event, boolean pointerDown) {
		tc.getOffsets().calculateEnvironment();
		tc.setDefaultEventType(getType(event), pointerDown);
	}

	private void startLongTouch(PointerState touchState) {
		if (tc.getMode() == EuclidianConstants.MODE_MOVE) {
			tc.getLongTouchManager().scheduleTimer(tc, (int) touchState.x, (int) touchState.y);
		}
	}

	private void checkMoveLongTouch() {
		if (tc.isDraggingBeyondThreshold()) {
			this.tc.getLongTouchManager().cancelTimer();
		}
	}

	/**
	 * Reset the pointers
	 */
	public void reset() {
		resetPointers();
		gestureTouches.clear();
		cancelTouchGesture();
	}

	private void resetPointers() {
		first = null;
		second = null;
		third = null;
	}

	private void onPointerMove(elemental2.dom.PointerEvent e, Element element) {
		if (isMouseReleaseLost(e)) {
			releaseLostPointer(e);
		}
		if (isPenStrokeInterrupted(e)) {
			onPointerDown(e, element);
		}
		if (isGestureTouch(e)) {
			if (touchArbiter != null) {
				touchArbiter.pointerMove(e.pointerId, convertEvent(e));
			}
		} else if (first != null && second != null) {
			if (second.id == e.pointerId) {
				second.x = e.offsetX / off.getZoomLevel();
				second.y = e.offsetY / off.getZoomLevel();
				twoPointersMove(first, second);
			} else if (first.id == e.pointerId) {
				first.x = e.offsetX / off.getZoomLevel();
				first.y = e.offsetY / off.getZoomLevel();
			}
		} else if (match(first, e) || match(second, e) || "mouse".equals(e.pointerType)) {
			this.tc.onPointerEventMove(convertEvent(e));
		}
		if (!"INPUT".equals(Js.<elemental2.dom.Element>uncheckedCast(e.target).tagName)) {
			e.preventDefault();
		}
		checkMoveLongTouch();
	}

	/*
	 * If type is "pen", move can only happen if the pen is touching the surface.
	 * In case we lost all pointers and we're getting pen movement,
	 * we assume that the last "pointerout" event was a glitch (happens on iPad).
	 * On Windows we can have hovering pen events => do not start a stroke
	 */
	private boolean isPenStrokeInterrupted(elemental2.dom.PointerEvent event) {
		return first == null
				&& second == null
				&& third == null
				&& NavigatorUtil.isiOS()
				&& lastOutId == event.pointerId
				&& "pen".equals(event.pointerType);
	}

	private boolean match(PointerState pointerState, elemental2.dom.PointerEvent event) {
		return pointerState != null && pointerState.id == event.pointerId;
	}

	private @Nullable PointerState findPointer(elemental2.dom.PointerEvent event) {
		if (match(first, event)) {
			return first;
		} else if (match(second, event)) {
			return second;
		} else {
			return match(third, event) ? third : null;
		}
	}

	private boolean isMouseReleaseLost(elemental2.dom.PointerEvent event) {
		// Mouse considered as pressed with no button held
		return "mouse".equals(event.pointerType)
				&& event.buttons == 0
				&& (match(first, event) || match(second, event));
	}

	private void releaseLostPointer(elemental2.dom.PointerEvent event) {
		PointerState lostPointer = findPointer(event);
		// converter holds the coordinates of the *last* processed event
		PointerEvent release = convertWithCoords(event, new GPoint2D(converter.x, converter.y));
		if (lostPointer != null) {
			release.setButton(lostPointer.button);
		}
		reset();
		setCapture(null);
		singleUp(release);
		setPointerType(event, false);
		CopyPasteW.stopCollectingCopyCalls();
	}

	private void onPointerDown(elemental2.dom.PointerEvent e, Element element) {
		if (findPointer(e) != null) {
			// Pointer went down twice without going up in between --> up-event was lost
			releaseLostPointer(e);
		}
		if (isTouch(e) && (tc.usesTouchGestureArbiter() || !gestureTouches.isEmpty())) {
			onTouchDown(e, element);
			return;
		}
		// a mouse or pen takes over from fingers
		cancelTouchGesture();
		if (first != null && second != null && third != null) {
			resetPointers();
			return;
		}
		lastOutCoords = null;
		setCapture(element);
		// APPS-5639 In mobile Safari copy only works from pointerup: collect now & run later
		CopyPasteW.startCollectingCopyCalls();
		if (first != null && second != null) {
			third = new PointerState(e);
			return;
		} else if (first != null) {
			second = new PointerState(e);
		} else {
			first = new PointerState(e);
		}
		// prevent touch but not mouse: make sure focus is moved
		if (!"mouse".equals(e.pointerType)) {
			e.preventDefault();
		}
		setPointerType(e, true);
		if (first != null && second != null) {
			twoPointersDown(first, second);
		} else {
			singleDown(convertEvent(e));
			if ("touch".equals(e.pointerType) && first != null) {
				startLongTouch(first);
			}
		}
	}

	private PointerEvent convertEvent(elemental2.dom.PointerEvent e) {
		converter.setCoords(e);
		PointerEvent ex = new PointerEvent(converter.x, converter.y, getType(e), off);
		adjust(ex, e);
		return ex;
	}

	private PointerEvent convertWithCoords(elemental2.dom.PointerEvent e, GPoint2D coords) {
		PointerEvent ex = new PointerEvent(coords.x, coords.y, getType(e), off);
		adjust(ex, e);
		return ex;
	}

	private void onPointerUp(elemental2.dom.PointerEvent event, Element element, boolean isLocal) {
		if (pointerCapture != element) {
			return;
		}
		event.stopPropagation();
		if (isGestureTouch(event)) {
			onTouchUp(event);
			return;
		}
		resetPointer(event);
		if (second == null && first == null) {
			setCapture(null);
		}
		if (match(third, event)) {
			return;
		}
		if (isLocal) {
			singleUp(convertEvent(event));
		} else if (lastOutCoords != null) {
			singleUp(convertWithCoords(event, lastOutCoords));
		}
		setPointerType(event, false);
		CopyPasteW.stopCollectingCopyCalls();
	}

	private void onPointerOut(elemental2.dom.PointerEvent event) {
		if (isGestureTouch(event) || (isTouch(event) && tc.usesTouchGestureArbiter())) {
			// fingers keep sending events to the view until they are lifted
			return;
		}
		lastOutId = event.pointerId;
		converter.setCoords(event);
		lastOutCoords = new GPoint2D(converter.x, converter.y);
		resetPointer(event);
		setPointerType(event, false);
	}

	private void resetPointer(elemental2.dom.PointerEvent event) {
		if (match(first, event)) {
			first = null;
		} else if (match(second, event)) {
			second = null;
		} else if (match(third, event)) {
			third = null;
		} else {
			resetPointers();
		}
	}

	/**
	 * @param element listening element (EV)
	 * @param globalHandlers global registrations
	 */
	public void attachTo(Element element, GlobalHandlerRegistry globalHandlers) {
		reset();
		// treat as global to avoid memory leak
		globalHandlers.addEventListener(
				element, "pointermove", evt -> onPointerMove(Js.uncheckedCast(evt), element));

		globalHandlers.addEventListener(
				element, "pointerdown", evt -> onPointerDown(Js.uncheckedCast(evt), element));

		globalHandlers.addEventListener(
				element, "pointerout", evt -> onPointerOut(Js.uncheckedCast(evt)));

		globalHandlers.addEventListener(element, "pointercancel", evt -> {
			elemental2.dom.PointerEvent event = Js.uncheckedCast(evt);
			if (isGestureTouch(event)) {
				onTouchCancel(event);
				return;
			}
			onPointerOut(event);
			tc.onPointerCancel();
		});

		// if pointer was released in the applet, process event coordinates like "pointerdown"
		globalHandlers.addEventListener(
				element, "pointerup", evt -> onPointerUp(Js.uncheckedCast(evt), element, true));
		// if pointer was released outside, use coordinates of the last pointer leaving the applet
		// stopPropagation makes sure only one "pointerup" handler runs
		globalHandlers.addEventListener(
				DomGlobal.window, "pointerup", evt -> onPointerUp(Js.uncheckedCast(evt), element, false));
	}

	/**
	 * Make the view capture all pointer events.
	 * @param view graphics view
	 */
	public static void startCapture(EuclidianViewW view) {
		setCapture(view.getPointerTarget());
	}

	private static void setCapture(Element element) {
		pointerCapture = element;
	}

	/**
	 * @param event pointer event
	 * @return event type
	 */
	public static PointerEventType getType(elemental2.dom.PointerEvent event) {
		try {
			return PointerEventType.valueOf(event.pointerType.toUpperCase(Locale.US));
		} catch (Exception ignored) {
			// no logging: too noisy
		}
		return PointerEventType.MOUSE;
	}
}
