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

package org.geogebra.web.html5.main.scripting;

import java.util.Arrays;

import org.geogebra.common.util.InjectJsInterop;
import org.geogebra.common.util.debug.Log;
import org.geogebra.gwtutil.JsObject;

import elemental2.core.Function;
import elemental2.core.JsArray;
import elemental2.dom.DomGlobal;
import elemental2.promise.Promise;
import jsinterop.annotations.JsFunction;
import jsinterop.annotations.JsOverlay;
import jsinterop.annotations.JsPackage;
import jsinterop.annotations.JsProperty;
import jsinterop.annotations.JsType;
import jsinterop.base.Js;
import jsinterop.base.JsPropertyMap;

@JsType(isNative = true, namespace = JsPackage.GLOBAL)
public class QuickJS {

	@JsOverlay
	static QuickJS get() {
		return Js.uncheckedCast(JsObject.of(DomGlobal.window).get("QJS"));
	}

	native Promise<Object> getQuickJS();

	@JsType(isNative = true, namespace = JsPackage.GLOBAL)
	public static class QuickJSContext {

		@InjectJsInterop
		public QuickJSHandle global;

		public Function callFunction;

		@InjectJsInterop
		public QuickJSRuntime runtime;

		@JsProperty
		public native QuickJSHandle getTrue();

		@JsProperty
		public native QuickJSHandle getFalse();

		@JsProperty
		public native QuickJSHandle getNull();

		@JsProperty
		public native QuickJSHandle getUndefined();

		public native Object unwrapResult(Object code);

		public native Object evalCode(String code);

		/**
		 * @param target object handle
		 * @param name property name
		 * @param value value
		 */
		public native void setProp(QuickJSHandle target, String name, Object value);

		public native QuickJSHandle newArray();

		public native QuickJSHandle newObject();

		public native QuickJSHandle newFunction(String name, MethodWrapper nativeFn);

		public native QuickJSHandle newNumber(Object rawResult);

		public native QuickJSHandle newString(Object function);

		public native void dispose();

		public native String typeof(Object rawResult);

		public native Object dump(Object sandboxArg);

		public native QuickJSHandle getProp(QuickJSHandle global, String s);

		public native QuickJSPromise newPromise();
	}

	@JsType(isNative = true, namespace = JsPackage.GLOBAL)
	static class ContextFactory {

		native QuickJSContext newContext();
	}

	@JsType(isNative = true, namespace = JsPackage.GLOBAL)
	public static class QuickJSHandle {

		public native void dispose();
	}

	@JsType(isNative = true, namespace = JsPackage.GLOBAL)
	public static class QuickJSPromise {

		public QuickJSHandle handle;

		public native void resolve(QuickJSHandle result);
	}

	@JsType(isNative = true, namespace = JsPackage.GLOBAL)
	public interface QuickJSRuntime {
		/**
		 * Must be called after a promise is resolved.
		 * <a href="https://github.com/justjake/quickjs-emscripten/blob/main/doc/quickjs-emscripten/classes/QuickJSRuntime.md#executependingjobs">QuickJS documentation</a>
		 */
		void executePendingJobs();
	}

	// this method would be a better fit for a non-native type, but it must be
	// in the same file as MethodWrapper class so that JsInterop with varargs works correctly
	@JsOverlay
	static Promise<Object> afterLibraryLoaded(Object exportedApi, SandboxConverter converter) {
		final JsPropertyMap<Object> bundle = JsObject.of(exportedApi);
		return QuickJS.get().getQuickJS().then(factory -> {
			QuickJSContext vm = Js.<QuickJS.ContextFactory>uncheckedCast(factory).newContext();
			QuickJSHandle ggbApplet = vm.newObject();
			QuickJSHandle console = vm.newObject();
			vm.setProp(vm.global, "window", vm.global);
			vm.setProp(vm.global, "console", console);
			vm.setProp(vm.global, "ggbApplet", ggbApplet);
			JsPropertyMap<?> methods = JsObject.of(exportedApi);
			methods.forEach(method -> addWrappedMethod(ggbApplet, method, bundle, method, vm, converter));
			JsPropertyMap<Object> consoleBundle = JsObject.of(DomGlobal.console);
			Arrays.asList("error", "info", "log", "warn")
					.forEach(
							method -> addWrappedMethod(console, method, consoleBundle, method, vm, converter));
			vm.setProp(vm.global, "open", vm.newFunction("", getWindowOpen(converter, vm)));
			addWrappedMethod(vm.global, "alert", bundle, "showTooltip", vm, converter);
			return Promise.resolve(vm);
		});
	}

	@JsOverlay
	private static MethodWrapper getWindowOpen(SandboxConverter converter, QuickJSContext vm) {
		return (sandboxArgs) -> {
			Object url =
					sandboxArgs.length > 0 ? converter.fromSandboxObject(sandboxArgs[0], vm) : Js.undefined();
			if (url instanceof String && ((String) url).startsWith("https://")) {
				DomGlobal.window.open((String) url);
				// do not return the new window handle
				return converter.toSandboxObject(JsPropertyMap.of(), vm);
			}
			Log.warn("HTTPS protocol expected: " + url);
			return converter.toSandboxObject(Js.undefined(), vm);
		};
	}

	@JsOverlay
	private static void addWrappedMethod(
			QuickJSHandle sanboxed,
			String method,
			JsPropertyMap<Object> bundle,
			String bundleMethod,
			QuickJSContext vm,
			SandboxConverter converter) {
		Function methodFn = (Function) bundle.get(bundleMethod);
		MethodWrapper methodWrapper = (sandboxArgs) -> {
			JsArray<Object> realArgs = new JsArray<>();
			for (Object sandboxArg : sandboxArgs) {
				realArgs.push(converter.fromSandboxObject(sandboxArg, vm));
			}
			Object rawResult = methodFn.apply(bundle, realArgs);
			return converter.toSandboxObject(rawResult, vm);
		};
		vm.setProp(sanboxed, method, vm.newFunction("", methodWrapper));
	}

	@JsFunction
	interface MethodWrapper {
		/**
		 * @param arguments sandboxed arguments
		 * @return sandboxed result
		 */
		Object call(Object... arguments);
	}
}
