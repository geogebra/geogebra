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

package org.geogebra.common.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.geogebra.common.main.error.ErrorLogger;
import org.geogebra.common.util.AsyncOperation;
import org.jspecify.annotations.Nullable;

public class LineAwareErrorCollector implements ErrorLogger {

	private int line = 0;
	private final List<ErrorAtLine> partialErrors = new ArrayList<>();

	record ErrorAtLine(int line, String message) {}

	/**
	 * Increase line number, should be called *before* line evaluation starts.
	 */
	public void increaseLineNumber() {
		line++;
	}

	/**
	 * Gets the collected error messages,
	 * @return all error messages reported, one per line.
	 */
	public String getAllErrors() {
		Function<ErrorAtLine, String> stringify =
				line > 1 ? err -> "Line " + err.line + ": " + err.message : ErrorAtLine::message;
		return partialErrors.stream().map(stringify).collect(Collectors.joining("\n"));
	}

	@Override
	public void showError(@Nullable String msg) {
		partialErrors.add(new ErrorAtLine(line, msg));
	}

	@Override
	public void showCommandError(String command, String message) {
		partialErrors.add(
				new ErrorAtLine(line, message.lines().limit(2).collect(Collectors.joining(" "))));
	}

	@Override
	public String getCurrentCommand() {
		return "";
	}

	@Override
	public boolean onUndefinedVariables(String string, AsyncOperation<String[]> callback) {
		return false;
	}

	@Override
	public void resetError() {
		partialErrors.clear();
	}

	@Override
	public void log(Throwable e) {
		// don't print in console
	}
}
