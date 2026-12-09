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

package org.geogebra.web.html5.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.geogebra.web.html5.main.DefaultExportedApi;
import org.geogebra.web.html5.main.TS;
import org.junit.Test;

import jsinterop.annotations.JsIgnore;

@SuppressWarnings("PMD.ClassNamingConventions")
public class TypescriptGenerator {

	static HashMap<String, String> types = new HashMap<>();

	static {
		types.put("long", "number");
		types.put("double", "number");
		types.put("int", "number");
		types.put("element", "Element");
		types.put("jspropertymap<java.lang.object>", "{[key:string]: any}");
		types.put("jspropertymap", "{[key:string]: any}");
		types.put("jsrunnable", "()=>void");
		types.put("stringconsumer", "(str:string)=>void");
		types.put("jsarray<java.lang.string>", "string[]");
		types.put("promise<java.lang.string>", "Promise<string>");
		types.put("[ljava.lang.string;", "string[]");
		types.put("[d", "number[]");
	}

	@Test
	@SuppressWarnings("PMD.SystemPrintln")
	public void generate() {
		Method[] methods = DefaultExportedApi.class.getMethods();
		Arrays.sort(methods, Comparator.comparing(Method::getName));
		for (Method mtd : methods) {
			if (mtd.getAnnotation(JsIgnore.class) == null
					&& mtd.getDeclaringClass() == DefaultExportedApi.class) {
				System.out.println(mtd.getName() + ": (" + mapTypes(mtd.getParameters()) + ") => "
						+ getType(
								mtd.getGenericReturnType(), mtd.getAnnotatedReturnType().getAnnotation(TS.class))
						+ ";");
			}
		}
	}

	@Test
	public void allMethodsShouldHaveReferenceEntry() throws IOException {
		String pathname = "../../../../integration/reference/modules/ROOT/pages/GeoGebra_Apps_API.adoc";
		// either not usable from JS or used for internal purposes only
		List<String> internal = List.of(
				"getExerciseFraction",
				"getFrameRate",
				"getGgbAPI",
				"getPenColor",
				"getPenSize",
				"logout",
				"setGgbAPI",
				"setPenColor",
				"doubleOrDefault",
				"setPenSize",
				"setScriptManager",
				"testDraw",
				"updateOrdering",
				"disableFpsMeasurement",
				"enableFpsMeasurement",
				"endDrawRecordingAndLogResults",
				"isExercise");
		File reference = new File(pathname);
		assumeTrue(reference.exists());
		String content = Files.readString(reference.toPath());
		Method[] methods = DefaultExportedApi.class.getDeclaredMethods();
		Arrays.sort(methods, Comparator.comparing(Method::getName));
		StringBuilder missing = new StringBuilder();
		for (Method mtd : methods) {
			if (!content.contains(mtd.getName())
					&& !mtd.getName().contains("$")
					&& !internal.contains(mtd.getName())) {
				missing
						.append("|")
						.append(mtd.getReturnType().getSimpleName())
						.append(" ")
						.append(mtd.getName())
						.append("(")
						.append(Arrays.stream(mtd.getParameters())
								.map(p -> p.getType().getSimpleName() + " " + p.getName())
								.collect(Collectors.joining(", ")))
						.append(")|6.0| ?\n");
			}
		}
		assertEquals("", missing.toString());
	}

	private String mapTypes(Parameter[] parameters) {
		return Arrays.stream(parameters)
				.map(p -> p.getName() + ":" + getType(p.getType(), p.getAnnotation(TS.class)))
				.collect(Collectors.joining(", "))
				.replace(":?", "?:");
	}

	private String getType(Type returnType, TS annotation) {
		if (annotation != null) {
			return annotation.value();
		}
		String simpleName;
		if (returnType instanceof Class) {
			simpleName = ((Class) returnType).getName();
		} else {
			simpleName = returnType.getTypeName();
		}
		simpleName = simpleName.toLowerCase(Locale.ROOT).replaceAll("^[a-zA-Z0-9.]*\\.", "");
		return types.getOrDefault(simpleName, simpleName);
	}
}
