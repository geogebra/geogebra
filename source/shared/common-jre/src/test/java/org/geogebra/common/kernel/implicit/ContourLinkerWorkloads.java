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

package org.geogebra.common.kernel.implicit;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.geogebra.common.AppCommonFactory;
import org.geogebra.common.euclidian.plot.implicit.BernsteinImplicitAlgo;
import org.geogebra.common.jre.headless.AppCommon;
import org.geogebra.common.kernel.MyPoint;
import org.geogebra.common.kernel.geos.GeoElement;
import org.jspecify.annotations.NonNull;

/** Deterministic five-curve segment streams for contour-linking regression tests. */
final class ContourLinkerWorkloads {
	private ContourLinkerWorkloads() {
		// Utility class.
	}

	static @NonNull MyPoint point(double x, double y) {
		return new MyPoint(x, y);
	}

	static @NonNull List<List<double[]>> fiveCurves(double shift, double scale) throws IOException {
		AppCommon app = AppCommonFactory.create();
		List<List<double[]>> streams = new ArrayList<>();
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(
				Objects.requireNonNull(
						ContourLinkerWorkloads.class.getResourceAsStream("five-sextics.txt")),
				StandardCharsets.UTF_8))) {
			for (String expression; (expression = reader.readLine()) != null; ) {
				GeoElement curve = (GeoElement) app.getKernel()
						.getAlgebraProcessor()
						.processAlgebraCommandNoExceptionHandling(
								expression,
								false,
								null,
								app.getKernel().getAlgebraProcessor().getEvalInfo(false),
								null)[0];
				RecordingLinker recording = new RecordingLinker();
				new BernsteinImplicitAlgo(
								new EuclidianViewBoundsRWSCMock(
										-5 * scale + shift, 5 * scale + shift, -5 * scale, 5 * scale, 1100, 700),
								curve,
								new ArrayList<>(),
								new ContourAssembler(recording),
								4)
						.compute();
				streams.add(recording.segments);
			}
		}
		return streams;
	}

	private static final class RecordingLinker extends ContourLinker {
		private final List<double[]> segments = new ArrayList<>();

		@Override
		public void link(@NonNull MyPoint p0, @NonNull MyPoint p1, boolean canSwap) {
			segments.add(new double[] {p0.x, p0.y, p1.x, p1.y, canSwap ? 1 : 0});
		}
	}
}
