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

package org.geogebra.desktop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InvalidClassException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serial;
import java.io.Serializable;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ContextFactory;
import org.mozilla.javascript.NativeObject;

class GeoGebraSerialFilterTest {

	private static final class SerializationEnabledFactory extends ContextFactory {
		@Override
		protected boolean hasFeature(Context cx, int featureIndex) {
			if (featureIndex == Context.FEATURE_JAVA_SERIALIZATION) {
				return true;
			}
			return super.hasFeature(cx, featureIndex);
		}
	}

	private static final class SideEffectProbe implements Serializable {
		@Serial
		private static final long serialVersionUID = 1L;

		static final AtomicBoolean DESERIALIZED = new AtomicBoolean(false);

		@Serial
		private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
			DESERIALIZED.set(true);
			in.defaultReadObject();
		}
	}

	@BeforeAll
	static void setupFilter() {
		GeoGebra.installSerialFilter();
	}

	@Test
	void filterIsInstalledAndIdempotent() {
		assertNotNull(ObjectInputFilter.Config.getSerialFilter());
		GeoGebra.installSerialFilter();
		assertNotNull(ObjectInputFilter.Config.getSerialFilter());
	}

	@Test
	void stringDeserializationIsAllowed() throws Exception {
		byte[] bytes = serialize("x^2 + 1");
		Object result = deserialize(bytes);
		assertEquals("x^2 + 1", result);
	}

	@Test
	void hashMapDeserializationIsRejected() throws Exception {
		HashMap<String, String> map = new HashMap<>();
		map.put("key", "value");
		byte[] bytes = serialize(map);
		assertThrows(InvalidClassException.class, () -> deserialize(bytes));
	}

	@Test
	void rhinoClassDeserializationIsRejected() throws Exception {
		try (Context ignored = new SerializationEnabledFactory().enterContext()) {
			byte[] bytes = serialize(new NativeObject());
			assertThrows(InvalidClassException.class, () -> deserialize(bytes));
		}
	}

	@Test
	void stringArrayDeserializationIsRejected() throws Exception {
		byte[] bytes = serialize(new String[] {"a", "b"});
		assertThrows(InvalidClassException.class, () -> deserialize(bytes));
	}

	@Test
	void arrayListDeserializationIsRejected() throws Exception {
		ArrayList<String> list = new ArrayList<>();
		list.add("A");
		byte[] bytes = serialize(list);
		assertThrows(InvalidClassException.class, () -> deserialize(bytes));
	}

	@Test
	void urlDeserializationIsRejected() throws Exception {
		byte[] bytes = serialize(URI.create("https://example.com").toURL());
		assertThrows(InvalidClassException.class, () -> deserialize(bytes));
	}

	@Test
	void readObjectSideEffectDoesNotExecute() throws Exception {
		SideEffectProbe.DESERIALIZED.set(false);
		byte[] bytes = serialize(new SideEffectProbe());
		assertThrows(InvalidClassException.class, () -> deserialize(bytes));
		assertFalse(SideEffectProbe.DESERIALIZED.get());
	}

	private static byte[] serialize(Object obj) throws IOException {
		ByteArrayOutputStream bos = new ByteArrayOutputStream();
		try (ObjectOutputStream oos = new ObjectOutputStream(bos)) {
			oos.writeObject(obj);
		}
		return bos.toByteArray();
	}

	private static Object deserialize(byte[] bytes) throws IOException, ClassNotFoundException {
		try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
			return ois.readObject();
		}
	}
}
