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

package org.geogebra.editor.share.util;

import java.util.List;

import org.geogebra.editor.share.catalog.Tag;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/** Decides whether the editor shows a command as a template, such as an integral or a sum */
public final class TemplateCommands {
	private TemplateCommands() {
		// utility class
	}

	/**
	 * @param commandName internal command name
	 * @return whether the editor can show the command as a template
	 */
	public static boolean isTemplateCommand(@Nullable String commandName) {
		return SumProductHelper.getTag(commandName) != null
				|| IntegralHelper.isIntegral(Tag.lookup(commandName));
	}

	/**
	 * @param commandName internal command name
	 * @param arguments arguments in editor syntax
	 * @return whether the editor shows the command with these arguments as a template
	 */
	public static boolean isTemplate(@NonNull String commandName, @NonNull List<String> arguments) {
		if (SumProductHelper.getTag(commandName) != null) {
			return arguments.size() == 4;
		}
		return isTemplateCommand(commandName)
				&& IntegralHelper.isInline(IntegralHelper.getIntegralForm(
						Tag.lookup(commandName),
						arguments.size(),
						i -> isVariable(arguments.get(i)),
						i -> isBoolean(arguments.get(i))));
	}

	private static boolean isVariable(String argument) {
		return argument.length() == 1 && Character.isLetter(argument.charAt(0));
	}

	private static boolean isBoolean(String argument) {
		return "true".equals(argument) || "false".equals(argument);
	}
}
