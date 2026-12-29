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

package org.geogebra.common.kernel.geos;

import org.geogebra.common.kernel.arithmetic.ExpressionNodeConstants;
import org.geogebra.common.kernel.kernelND.GeoElementND;
import org.geogebra.common.main.App;
import org.geogebra.common.main.Localization;
import org.geogebra.common.main.ScreenReader;
import org.geogebra.editor.share.util.Unicode;

import com.himamis.retex.renderer.share.TeXFormula;
import com.himamis.retex.renderer.share.serialize.TeXAtomSerializer;

/**
 * String builder wrapper for screen reader; avoids double spaces and dots.
 *
 * @author Zbynek
 */
public class ScreenReaderBuilder {
	public static final int MANY_PRIMES = 4;
	private final Localization loc;
	private final StringBuilder sb = new StringBuilder();
	private boolean isMobile = false;
	private TeXAtomSerializer texAtomSerializer;

	/**
	 * Default constructor
	 */
	public ScreenReaderBuilder(Localization loc) {
		this.loc = loc;
	}

	/**
	 * Constructor
	 * @param isMobile whether the user is on a mobile device or desktop
	 */
	public ScreenReaderBuilder(Localization loc, boolean isMobile) {
		this.isMobile = isMobile;
		this.loc = loc;
	}

	/**
	 * Append string, make sure . is followed by space.
	 *
	 * @param o
	 *            string to be appended
	 */
	public void append(String o) {
		if (sb.length() > 0 && sb.charAt(sb.length() - 1) == '.') {
			sb.append(" "); // ad space after each dot
		}
		sb.append(o);
	}

	@Override
	public String toString() {
		return sb.toString();
	}

	/**
	 * Append space, avoid double space.
	 */
	public void appendSpace() {
		if (sb.length() > 0 && sb.charAt(sb.length() - 1) != ' ') {
			sb.append(" ");
		}
	}

	/**
	 * End a sentence. By default this is just a space (to avoid reading
	 * "period") but subclasses may use actual "." e.g. for tests.
	 */
	public void endSentence() {
		appendSpace();
	}

	/**
	 * @return wrapped string builder
	 */
	protected StringBuilder getStringBuilder() {
		return sb;
	}

	/**
	 *
	 * @return whether the user is on mobile or desktop
	 */
	public boolean isMobile() {
		return isMobile;
	}

	/**
	 * @param root formula to append
	 */
	public void appendLaTeX(String root, App app) {
		TeXAtomSerializer serializer = getTexAtomSerializer(app);
		TeXFormula texFormula = new TeXFormula();
		texFormula.setLaTeX(root);
		append(serializer.serialize(texFormula.root));
	}

	private TeXAtomSerializer getTexAtomSerializer(App app) {
		if (texAtomSerializer == null) {
			app.getDrawEquation().checkFirstCall();
			texAtomSerializer = new TeXAtomSerializer(ScreenReader.getSerializationAdapter(app));
		}
		return texAtomSerializer;
	}

	/**
	 * Appends a translation given by key and default.
	 * @param key translation key
	 * @param fallback to be used if translation not available
	 */
	public void appendMenuDefault(String key, String fallback) {
		sb.append(loc.getMenuDefault(key, fallback));
	}

	/**
	 * Appends the label in readable form.
	 * @param label to append.
	 */
	public void appendLabel(String label, App app) {
		if (label == null) {
			return;
		}

		if (label.endsWith("'")) {
			convertPrimes(label, loc, sb);
		} else {
			sb.append(ScreenReader.convertToReadable(label, app));
		}
	}

	private static void convertPrimes(String label, Localization loc, StringBuilder sb) {
		int apostropheIdx = label.length() - 1;
		int count = 0;
		while (apostropheIdx > 0 && label.charAt(apostropheIdx) == '\'') {
			count++;
			apostropheIdx--;
		}
		int end = label.length() - count;
		sb.append(label, 0, end);

		if (count < MANY_PRIMES) {
			appendNamedPrime(sb, count, loc);
		} else {
			appendManyPrimes(sb, count, loc);
		}
	}

	private static void appendNamedPrime(StringBuilder sb, int count, Localization loc) {
		sb.append(" ");
		if (count == 2) {
			sb.append(loc.getMenuDefault("ScreenReader.doublePrime", "double prime"));
		} else if (count == 3) {
			sb.append(loc.getMenuDefault("ScreenReader.triplePrime", "triple prime"));
		} else {
			sb.append(getPrime(loc));
		}
		sb.append(" ");
	}

	private static void appendManyPrimes(StringBuilder sb, int count, Localization loc) {
		for (int i = 0; i < count; i++) {
			sb.append(" ");
			sb.append(getPrime(loc));
		}
		sb.append(" ");
	}

	private static String getPrime(Localization loc) {
		return loc.getMenuDefault("ScreenReader.prime", "prime");
	}

	protected void appendDegreeIfNeeded(GeoElementND geo, String valueString) {
		if (geo.getKernel().getApplication().getScreenReaderTemplate().getStringType()
				== ExpressionNodeConstants.StringType.SCREEN_READER_ASCII) {
			append(degreeReplaced(geo, valueString, " "));
		} else {
			append(valueString);
		}
	}

	protected void appendLatexDegreeIfNeeded(GeoElement geo, String valueString) {
		appendLaTeX(valueString, geo.getKernel().getApplication());
		appendSpace();
	}

	private String degreeReplaced(GeoElementND geo, String valueString, String space) {
		String degreeReadable =
				geo.isSingularValue() ? ScreenReader.getDegree(loc) : ScreenReader.getDegrees(loc);

		return containsDegree(valueString)
				? valueString.replace(Unicode.DEGREE_STRING, space + degreeReadable)
				: valueString;
	}

	private boolean containsDegree(String valueString) {
		return valueString.contains(Unicode.DEGREE_STRING)
				|| valueString.contains(Unicode.DEGREE_STRING + "$");
	}
}
