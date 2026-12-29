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

package org.geogebra.common.main;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.geogebra.common.euclidian.CoordSystemListener;
import org.geogebra.common.euclidian.EuclidianConstants;
import org.geogebra.common.euclidian.EuclidianViewInterfaceCommon;
import org.geogebra.common.kernel.Construction;
import org.geogebra.common.kernel.ConstructionDefaults;
import org.geogebra.common.kernel.Kernel;
import org.geogebra.common.kernel.algos.AlgoDispatcher;
import org.geogebra.common.kernel.algos.AlgoElement;
import org.geogebra.common.kernel.algos.AlgoExtremumMulti;
import org.geogebra.common.kernel.algos.AlgoExtremumPolynomial;
import org.geogebra.common.kernel.algos.AlgoIntersectPolynomialLine;
import org.geogebra.common.kernel.algos.AlgoRemovableDiscontinuity;
import org.geogebra.common.kernel.algos.AlgoRoots;
import org.geogebra.common.kernel.algos.AlgoRootsPolynomial;
import org.geogebra.common.kernel.algos.Algos;
import org.geogebra.common.kernel.arithmetic.Command;
import org.geogebra.common.kernel.arithmetic.EquationValue;
import org.geogebra.common.kernel.arithmetic.Functional;
import org.geogebra.common.kernel.arithmetic.MyVecNode;
import org.geogebra.common.kernel.arithmetic.PolyFunction;
import org.geogebra.common.kernel.commands.CmdIntersect;
import org.geogebra.common.kernel.commands.Commands;
import org.geogebra.common.kernel.geos.GeoConic;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoFunction;
import org.geogebra.common.kernel.geos.GeoFunctionable;
import org.geogebra.common.kernel.geos.GeoLine;
import org.geogebra.common.kernel.geos.GeoList;
import org.geogebra.common.kernel.geos.GeoPoint;
import org.geogebra.common.kernel.geos.GeoSymbolic;
import org.geogebra.common.kernel.geos.PointProperties;
import org.geogebra.common.kernel.kernelND.GeoElementND;
import org.geogebra.common.plugin.EuclidianStyleConstants;
import org.geogebra.common.plugin.Event;
import org.geogebra.common.plugin.EventListener;
import org.geogebra.common.plugin.EventType;
import org.jspecify.annotations.Nullable;

import com.google.j2objc.annotations.Weak;

/**
 * Special point manager.
 *
 */
public class SpecialPointsManager implements UpdateSelection, EventListener, CoordSystemListener {

	@Weak
	private final Kernel kernel;

	private List<GeoElement> specPoints;
	private final List<SpecialPointsListener> specialPointsListeners = new ArrayList<>();
	private final GeoPoint defaultPoint;
	private boolean isUpdating = false;
	private boolean restrictedToGraphicsViewSelection = false;
	private @Nullable GeoElement graphicsViewSelectedGeo;
	/**
	 * storing the special points parent algos: needed for iOS as GeoElement as only weak
	 * reference to its parent algo
	 */
	private final List<AlgoElement> specPointAlgos;

	/**
	 * @param kernel
	 *            kernel
	 */
	public SpecialPointsManager(Kernel kernel) {
		this.kernel = kernel;
		specPointAlgos = new ArrayList<>();
		defaultPoint = (GeoPoint) kernel
				.getConstruction()
				.getConstructionDefaults()
				.getDefaultGeo(ConstructionDefaults.DEFAULT_POINT_PREVIEW);
		App app = kernel.getApplication();
		app.getSelectionManager().addListener(this);
		app.getEventDispatcher().addEventListener(this);
		app.getActiveEuclidianView().getEuclidianController().addZoomerListener(this);
	}

	/**
	 * Updates the special points of the geo.
	 *
	 * @param geo
	 *            geo which special points will be updated
	 */
	public void updateSpecialPoints(GeoElement geo) {
		App application = kernel.getApplication();
		if (!application.getConfig().hasPreviewPoints() || isUpdating) {
			return;
		}
		// Prevent calling update special points recursively
		isUpdating = true;

		clearSpecPoints();
		if (EuclidianConstants.isMoveOrSelectionMode(application.getMode())
				&& isAllowedForGeo(getGeoForSpecialPoints(geo))) {
			updateSpecialPointsInternal(geo);
		} else {
			// the selection changed outside of the Graphics View
			graphicsViewSelectedGeo = null;
		}
		fireSpecialPointsChangedEvent();

		isUpdating = false;
	}

	/**
	 * Restricts the special points to those of the geo that the user selected in the
	 * Graphics View: special points are never shown automatically (APPS-7931).
	 *
	 * @param restricted whether to apply the restriction
	 */
	public void setRestrictedToGraphicsViewSelection(boolean restricted) {
		restrictedToGraphicsViewSelection = restricted;
		graphicsViewSelectedGeo = null;
	}

	/**
	 * Notifies the manager that the user selected a geo by clicking or tapping on it in
	 * the Graphics View. Call this before the selection itself is updated.
	 *
	 * @param geo geo hit in the Graphics View, or null if none was hit
	 */
	public void setGraphicsViewSelectedGeo(@Nullable GeoElement geo) {
		graphicsViewSelectedGeo = geo;
	}

	private boolean isAllowedForGeo(@Nullable GeoElement geo) {
		if (!restrictedToGraphicsViewSelection) {
			return true;
		}
		return geo != null && geo == graphicsViewSelectedGeo;
	}

	private void updateSpecialPointsInternal(GeoElement geo0) {
		GeoElement geo = getGeoForSpecialPoints(geo0);
		if (geo != null) {
			updateSpecialPointsForGeo(geo);
		}
	}

	private void updateSpecialPointsForGeo(GeoElement geoElement) {
		ArrayList<GeoElement> newPoints = new ArrayList<>();
		boolean canBeRemoved = geoElement.canBeRemovedAsInput();
		try {
			geoElement.setCanBeRemovedAsInput(false);
			getSpecPoints(geoElement, newPoints);
			if (!newPoints.isEmpty()) {
				specPoints = new ArrayList<>(newPoints);
			}
		} finally {
			geoElement.setCanBeRemovedAsInput(canBeRemoved);
		}
	}

	private void clearSpecPoints() {
		// we set parent algorithm to null due to weak reference in iOS
		if (specPoints != null) {
			for (GeoElement geo : specPoints) {
				geo.setParentAlgorithm(null);
			}
		}
		specPointAlgos.clear();
		specPoints = null;
	}

	private GeoElement getGeoForSpecialPoints(GeoElement geo) {
		List<GeoElement> selectedGeos =
				kernel.getApplication().getSelectionManager().getSelectedGeos();
		return geo == null && selectedGeos != null && !selectedGeos.isEmpty()
				? selectedGeos.get(0)
				: geo;
	}

	private void getSpecPoints(GeoElementND geo, ArrayList<GeoElement> retList) {
		if (!shouldShowSpecialPoints(geo)) {
			return;
		}
		boolean xAxis = kernel.getApplication().getActiveEuclidianView().getShowAxis(0);
		boolean yAxis = kernel.getApplication().getActiveEuclidianView().getShowAxis(1);
		if (!xAxis && !yAxis) {
			return;
		}
		Construction cons = kernel.getConstruction();
		boolean silentMode = kernel.isSilentMode();
		boolean suppressLabelsActive = cons.isSuppressLabelsActive();
		kernel.setSilentMode(true);
		GeoElementND unwrapped = geo.unwrapSymbolic();
		if (unwrapped == null) {
			return;
		}
		try {
			unwrapped.setCanBeRemovedAsInput(false);
			doGetSpecialPoints(unwrapped, xAxis, yAxis, retList);
			// Can be of function or equation
			if (hasIntersectsBetween(geo)) {
				getIntersectsBetween(geo, retList);
			}
		} catch (Throwable ignored) {
			// ignore
		} finally {
			unwrapped.setCanBeRemovedAsInput(true);
			kernel.setSilentMode(silentMode);
			cons.setSuppressLabelCreation(suppressLabelsActive);
		}
	}

	private void doGetSpecialPoints(
			GeoElementND geo, boolean xAxis, boolean yAxis, ArrayList<GeoElement> retList) {
		if (geo instanceof GeoFunction
				&& !Algos.isUsedFor(Commands.LineGraph, geo)
				&& !geo.isInequality()) {
			getFunctionSpecialPoints((GeoFunction) geo, xAxis, yAxis, retList);
		} else if (geo instanceof EquationValue) {
			getEquationSpecialPoints(geo, xAxis, yAxis, retList);
		} else if (isPointList(geo)) {
			((GeoList) geo).elements().forEach(element -> {
				if (element instanceof GeoPoint) {
					retList.add(element);
				}
			});
		}
	}

	private void getFunctionSpecialPoints(
			GeoFunction geo, boolean xAxis, boolean yAxis, ArrayList<GeoElement> retList) {
		PolyFunction poly =
				geo.getFunction().expandToPolyFunction(geo.getFunctionExpression(), false, true);
		if (xAxis && (poly == null || poly.getDegree() > 0)) {
			if (!geo.isPolynomialFunction(true) && geo.isDefined()) {
				EuclidianViewInterfaceCommon view = kernel.getApplication().getActiveEuclidianView();

				AlgoRoots algoRoots = new AlgoRoots(
						kernel.getConstruction(), null, geo, view.getXminObject(), view.getXmaxObject(), false);
				processAlgo(geo, algoRoots, retList);
			} else {
				AlgoRootsPolynomial algoRootsPolynomial =
						new AlgoRootsPolynomial(kernel.getConstruction(), null, geo, false);
				processAlgo(geo, algoRootsPolynomial, retList);
			}
		}
		if (poly == null || poly.getDegree() > 1) {
			if (!geo.isPolynomialFunction(true) || (poly != null && poly.isMaxDegreeReached())) {
				EuclidianViewInterfaceCommon view = this.kernel.getApplication().getActiveEuclidianView();
				AlgoExtremumMulti algoExtremumMulti = new AlgoExtremumMulti(
						kernel.getConstruction(), null, geo, view.getXminObject(), view.getXmaxObject(), false);
				processAlgo(geo, algoExtremumMulti, retList);
			} else {
				addExtremumPoly(geo, retList);
			}
		}
		AlgoRemovableDiscontinuity algoRemovableDiscontinuity =
				new AlgoRemovableDiscontinuity(kernel.getConstruction(), geo, null, false, false);
		processAlgo(
				geo, algoRemovableDiscontinuity, retList, EuclidianStyleConstants.POINT_STYLE_CIRCLE);

		if (yAxis) {
			AlgoIntersectPolynomialLine algoPolynomialLine = new AlgoIntersectPolynomialLine(
					kernel.getConstruction(), geo, kernel.getConstruction().getYAxis());
			processAlgo(geo, algoPolynomialLine, retList);
		}
	}

	private void addExtremumPoly(GeoFunctionable geo, ArrayList<GeoElement> retList) {
		AlgoExtremumPolynomial algoExtremumPolynomial =
				new AlgoExtremumPolynomial(kernel.getConstruction(), null, geo, false);
		processAlgo(geo, algoExtremumPolynomial, retList);
	}

	private void getEquationSpecialPoints(
			GeoElementND geo, boolean xAxis, boolean yAxis, ArrayList<GeoElement> retList) {
		GeoLine xAxisLine = kernel.getXAxis();
		GeoLine yAxisLine = kernel.getYAxis();
		if (geo == xAxisLine || geo == yAxisLine) {
			return;
		}
		Command cmd = new Command(kernel, "Intersect", false);
		CmdIntersect intersect = new CmdIntersect(kernel);

		if (xAxis) {
			getSpecialPointsIntersect(geo, xAxisLine, intersect, cmd, retList);
		}
		if (yAxis) {
			getSpecialPointsIntersect(geo, yAxisLine, intersect, cmd, retList);
		}
		if (geo.isGeoConic() && geo.isRealValuedFunction()) {
			addExtremumPoly((GeoConic) geo, retList);
		}
	}

	private void getIntersectsBetween(GeoElementND geo, ArrayList<GeoElement> retList) {
		Construction cons = kernel.getConstruction();
		GeoLine xAxisLine = kernel.getXAxis();
		GeoLine yAxisLine = kernel.getYAxis();
		if (geo == xAxisLine || geo == yAxisLine) {
			return;
		}
		Command cmd = new Command(kernel, "Intersect", false);
		CmdIntersect intersect = new CmdIntersect(kernel);

		Set<GeoElement> elements = new TreeSet<>(cons.getGeoSetConstructionOrder());
		for (GeoElement element : elements) {
			if (hasIntersectsBetween(element) && element != geo && element.isEuclidianVisible()) {
				getSpecialPointsIntersect(geo, element, intersect, cmd, retList);
			}
		}
	}

	private void getSpecialPointsIntersect(
			GeoElementND element,
			GeoElement secondElement,
			CmdIntersect intersect,
			Command cmd,
			ArrayList<GeoElement> retList) {
		AlgoDispatcher dispatcher = kernel.getAlgoDispatcher();
		boolean oldValue = dispatcher.isIntersectCacheEnabled();
		dispatcher.setIntersectCacheEnabled(false);

		List<AlgoElement> algoElements = element.getAlgorithmList();
		List<AlgoElement> oldAlgoList = new ArrayList<>(algoElements);
		try {
			GeoElement[] elements =
					intersect.intersect2(new GeoElement[] {element.toGeoElement(), secondElement}, cmd);
			List<AlgoElement> newAlgoList = new ArrayList<>(element.getAlgorithmList());
			newAlgoList.stream().filter(algo -> !oldAlgoList.contains(algo)).forEach(algo -> {
				element.removeAlgorithm(algo);
				secondElement.removeAlgorithm(algo);
				storeAlgo(algo);
			});

			add(elements, retList);
		} catch (Throwable ignored) {
			// ignore
		} finally {
			dispatcher.setIntersectCacheEnabled(oldValue);
		}
	}

	private static boolean shouldShowSpecialPoints(GeoElementND geo) {
		GeoElementND geoTwin = geo.unwrapSymbolic();
		return geo.isEuclidianShowable()
				&& (geoTwin instanceof GeoFunction
						|| geoTwin instanceof EquationValue
						|| geoTwin instanceof GeoSymbolic
						|| isPointList(geoTwin))
				&& !geoTwin.isGeoSegment()
				&& geoTwin.isVisible()
				&& geoTwin.isDefined()
				&& geoTwin.isEuclidianVisible()
				&& !geoTwin.isGeoElement3D();
	}

	private static boolean isPointList(GeoElementND geo) {
		return geo instanceof GeoList
				&& geo.getDefinition() != null
				&& geo.getDefinition().unwrap() instanceof MyVecNode;
	}

	private static boolean hasIntersectsBetween(GeoElementND element) {
		return element instanceof EquationValue || element instanceof Functional;
	}

	private void processAlgo(
			GeoElementND element, AlgoElement algoElement, ArrayList<GeoElement> retList) {
		processAlgo(element, algoElement, retList, defaultPoint.getPointStyle());
	}

	private void processAlgo(
			GeoElementND element,
			AlgoElement algoElement,
			ArrayList<GeoElement> retList,
			int pointStyle) {
		storeAlgo(algoElement);
		element.removeAlgorithm(algoElement);
		GeoElement[] outputElements = algoElement.getOutput();
		add(outputElements, retList, pointStyle);
	}

	private void add(GeoElement[] elements, ArrayList<GeoElement> retList) {
		add(elements, retList, defaultPoint.getPointStyle());
	}

	private void add(GeoElement[] elements, ArrayList<GeoElement> retList, int pointStyle) {
		for (GeoElement outputElement : elements) {
			if (outputElement != null) {
				outputElement.remove();
				outputElement.setAdvancedVisualStyle(defaultPoint);
				if (outputElement instanceof PointProperties) {
					PointProperties point = (PointProperties) outputElement;
					point.setPointStyle(pointStyle);
				}
				retList.add(outputElement);
			}
		}
	}

	/**
	 * @return the List of Preview points of the currently selected functions or
	 *         null if there is none
	 */
	public List<GeoElement> getSelectedPreviewPoints() {
		return specPoints;
	}

	@Override
	public void updateSelection(boolean updateProperties) {
		updateSelection();
	}

	/**
	 * Updates special points when the selection updated.
	 */
	public void updateSelection() {
		updateSpecialPoints(null);
	}

	@Override
	public void sendEvent(Event evt) {
		if (evt.type == EventType.DESELECT) {
			updateSelection();
		}
	}

	@Override
	public void onCoordSystemChanged() {
		updateSpecialPoints(null);
	}

	/**
	 * Register special points listener
	 * @param listener listener
	 */
	public void registerSpecialPointsListener(SpecialPointsListener listener) {
		specialPointsListeners.add(listener);
	}

	/**
	 * Unregister special points listener
	 * @param listener listener
	 */
	public void deregisterSpecialPointsListener(SpecialPointsListener listener) {
		specialPointsListeners.remove(listener);
	}

	private void fireSpecialPointsChangedEvent() {
		for (SpecialPointsListener listener : specialPointsListeners) {
			listener.specialPointsChanged(this, specPoints);
		}
	}

	private void storeAlgo(AlgoElement algo) {
		// we need to store parent algos due to weak reference in iOS
		specPointAlgos.add(algo);
	}
}
