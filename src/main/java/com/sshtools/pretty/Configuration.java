package com.sshtools.pretty;

import static com.sshtools.jajafx.FXUtil.maybeQueue;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.sshtools.jini.Data;
import com.sshtools.jini.Data.Handle;
import com.sshtools.jini.INI;
import com.sshtools.jini.INI.Section;
import com.sshtools.jini.config.INISet;
import com.sshtools.jini.config.INISet.Scope;
import com.sshtools.jini.config.Monitor;
import com.sshtools.jini.schema.INISchema;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.StringProperty;
import javafx.beans.value.ChangeListener;
import javafx.scene.control.SingleSelectionModel;

public final class Configuration {
	static Logger LOG = LoggerFactory.getLogger(Configuration.class);

	final static ResourceBundle RESOURCES = ResourceBundle.getBundle(Configuration.class.getName());

	private final INISet iniSet;
	private final INI ini;

	Configuration(Monitor monitor) {

		iniSet = new INISet.Builder("pretty").
				withApp(CiMode.configurationApplicationId()).
				withMonitor(monitor).
//				withDefault(Configuration.class, "Configuration.ini").
				withSchema(Configuration.class, "Configuration.schema.ini").build();

		ini = iniSet.document();

	}

	public Section port(String name) {
		return Arrays.asList(ini.allSections()).stream()
				.filter(s -> s.key().equals(Constants.SERIAL_PORT_SECTION) && s.get(Constants.DEVICE_KEY, name).equals(name))
				.findFirst().orElseGet(() -> {
					var sec = ini.create(Constants.SERIAL_PORT_SECTION);
					sec.put(Constants.DEVICE_KEY, name);
					return sec;
				});
	}

	public Section transfers() {
		return ini.obtainSection(Constants.TRANSFERS_SECTION);
	}

	public Section terminal() {
		return ini.obtainSection(Constants.TERMINAL_SECTION);
	}

	public Section ui() {
		return ini.obtainSection(Constants.UI_SECTION);
	}

	public Section status() {
		return ini.obtainSection(Constants.STATUS_SECTION);
	}

	public Section debug() {
		return ini.obtainSection(Constants.DEBUG_SECTION);
	}

	public Section pricli() {
		return ini.obtainSection(Constants.PRICLI_SECTION);
	}

	public INI document() {
		return ini;
	}

	public INISchema schema() {
		return iniSet.schema();
	}

	public Path dir() {
		return iniSet.appPathForScope(Scope.USER);
	}

	public Handle bindIntegerObject(ObjectProperty<Integer> observable, String key, String... path) {
		var sec = resolve(ini, path);
		var vuhndl = sec.onValueUpdate(ve -> {
			maybeQueue(() -> {
				if (ve.key().equals(key))
					observable.set(sec.getInt(key));
			});
		});
		observable.setValue(sec.getInt(key));
		ChangeListener<Integer> l = (c, o, n) -> {
			sec.put(key, n);
		};
		observable.addListener(l);
		return () -> {
			observable.removeListener(l);
			vuhndl.close();
		};
	}

	public <E extends Enum<E>> Handle bind(Class<E> clazz, SingleSelectionModel<E> observable, String key,
			String... path) {
		var sec = resolve(ini, path);
		var vuhndl = sec.onValueUpdate(ve -> {
			maybeQueue(() -> {
				if (ve.key().equals(key)) {
					observable.select(sec.getEnum(clazz, key));
				}
			});
		});
		observable.select(resolve(ini, path).getEnum(clazz, key));
		ChangeListener<E> l = (c, o, n) -> {
			sec.putEnum(key, n);
		};
		observable.selectedItemProperty().addListener(l);
		return () -> {
			observable.selectedItemProperty().removeListener(l);
			vuhndl.close();
		};

	}

	public Handle bind(BooleanProperty observable, String key, String... path) {
		var sec = resolve(ini, path);
		var vuhndl = sec.onValueUpdate(ve -> {
			maybeQueue(() -> {
				if (ve.key().equals(key))
					observable.set(sec.getBoolean(key));
			});
		});
		observable.setValue(sec.getBoolean(key));
		ChangeListener<Boolean> l = (c, o, n) -> {
			sec.put(key, n);
		};
		observable.addListener(l);
		return () -> {
			observable.removeListener(l);
			vuhndl.close();
		};
	}

	public Handle bindStringObject(ObjectProperty<String> observable, String key, String... path) {
		var sec = resolve(ini, path);
		var vuhndl = sec.onValueUpdate(ve -> {
			maybeQueue(() -> {
				if (ve.key().equals(key))
					observable.set(sec.get(key));
			});
		});
		observable.setValue(sec.get(key));
		ChangeListener<String> l = (c, o, n) -> {
			sec.put(key, n);
		};
		observable.addListener(l);
		return () -> {
			observable.removeListener(l);
			vuhndl.close();
		};
	}


	public Handle bind(StringProperty observable, String key, String... path) {
		var sec = resolve(ini, path);
		var vuhndl = sec.onValueUpdate(ve -> {
			maybeQueue(() -> {
				if (ve.key().equals(key))
					observable.set(sec.get(key));
			});
		});
		observable.setValue(sec.get(key));
		ChangeListener<String> l = (c, o, n) -> {
			sec.put(key, n);
		};
		observable.addListener(l);
		return () -> {
			observable.removeListener(l);
			vuhndl.close();
		};
	}

	public Handle bind(DoubleProperty observable, String key, String... path) {
		var sec = resolve(ini, path);
		var vuhndl = sec.onValueUpdate(ve -> {
			maybeQueue(() -> {
				if (ve.key().equals(key))
					observable.set(sec.getDouble(key));
			});
		});
		observable.setValue(sec.getDouble(key));
		ChangeListener<Number> l = (c, o, n) -> {
			sec.put(key, n.doubleValue());
		};
		observable.addListener(l);
		return () -> {
			observable.removeListener(l);
			vuhndl.close();
		};
	}

	public Handle bindInteger(Consumer<Integer> setter, Supplier<Integer> getter, String key, String... path) {
		var sec = resolve(ini, path);
		var vuhndl = sec.onValueUpdate(ve -> {
			maybeQueue(() -> {
				if (ve.key().equals(key)) {
					var val = sec.getInt(key);
					if (getter == null || !Objects.equals(val, getter.get())) {
						setter.accept(val);
					}
				}
			});
		});
		setter.accept(sec.getInt(key));
		return () -> {
			vuhndl.close();
		};
	}

	public Handle bindFloat(Consumer<Float> setter, Supplier<Float> getter, String key, String... path) {
		var sec = resolve(ini, path);
		var vuhndl = sec.onValueUpdate(ve -> {
			maybeQueue(() -> {
				if (ve.key().equals(key)) {
					var val = sec.getFloat(key);
					if (getter == null || !Objects.equals(val, getter.get())) {
						setter.accept(val);
					}
				}
			});
		});
		setter.accept(sec.getFloat(key));
		return () -> {
			vuhndl.close();
		};
	}

	public Handle bindString(Consumer<String> setter, Supplier<String> getter, String key, String... path) {
		var sec = resolve(ini, path);
		var vuhndl = sec.onValueUpdate(ve -> {
			maybeQueue(() -> {
				if (ve.key().equals(key)) {
					var val = sec.get(key);
					if (getter == null || !Objects.equals(val, getter.get())) {
						setter.accept(val);
					}
				}
			});
		});
		if(sec.contains(key)) {
			setter.accept(sec.get(key));
		}
		return () -> {
			vuhndl.close();
		};
	}

	public Handle bindStrings(Consumer<String[]> setter, Supplier<String[]> getter, String key, String... path) {
		var sec = resolve(ini, path);
		var vuhndl = sec.onValueUpdate(ve -> {
			maybeQueue(() -> {
				if (ve.key().equals(key)) {
					var val = sec.getAll(key);
					if (getter == null || !Arrays.equals(val, getter.get())) {
						setter.accept(val);
					}
				}
			});
		});
		setter.accept(sec.getAll(key));
		return () -> {
			vuhndl.close();
		};
	}

	public <E extends Enum<E>> Handle bindEnum(Class<E> clazz, Consumer<E> setter, Supplier<E> getter, String key,
			String... path) {
		var sec = resolve(ini, path);
		var vuhndl = sec.onValueUpdate(ve -> {
			maybeQueue(() -> {
				if (ve.key().equals(key)) {
					var val = sec.getEnum(clazz, key);
					if (getter == null || !Objects.equals(val, getter.get())) {
						setter.accept(val);
					}
				}
			});
		});
		setter.accept(sec.getEnum(clazz, key));
		return () -> {
			vuhndl.close();
		};
	}

	public Handle bindBoolean(Consumer<Boolean> setter, Supplier<Boolean> getter, String key, String... path) {
		var sec = resolve(ini, path);
		var vuhndl = sec.onValueUpdate(ve -> {
			maybeQueue(() -> {
				if (ve.key().equals(key)) {
					var val = sec.getBoolean(key);
					if (getter == null || !Objects.equals(val, getter.get())) {
						setter.accept(val);
					}
				}
			});
		});
		setter.accept(sec.getBoolean(key));
		return () -> {
			vuhndl.close();
		};
	}

	private Data resolve(Data root, String... path) {
		return path.length == 0 ? root : (root.containsSection(path) ? root.section(path) : root.create(path));
	}


	public static Path expandSpecialLocalPath(Path path) {
		var pathStr = path.toString();
		var expStr = expandSpecialLocalPath(pathStr);
		return pathStr.equals(expStr) ? path : Paths.get(pathStr);
	}

	public static String expandSpecialLocalPath(String pathStr) {
		if (pathStr.equals("~") || pathStr.startsWith("~/") || pathStr.startsWith("~\\")) {
			return System.getProperty("user.home") + pathStr.substring(1);
		} else
			return pathStr;
	}
}
