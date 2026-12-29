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

package org.geogebra.test;

import java.util.ArrayList;

import org.geogebra.common.plugin.Event;
import org.geogebra.common.plugin.EventListener;

public class EventAccumulator implements EventListener {

	private final ArrayList<String> evts = new ArrayList<>();

	@Override
	public void sendEvent(Event evt) {
		evts.add(evt.type + " " + (evt.argument == null ? evt.targets : evt.argument));
	}

	public ArrayList<String> getEvents() {
		return evts;
	}

	@Override
	public void reset() {
		evts.clear();
	}
}
