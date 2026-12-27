package com.sshtools.pretty;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.sshtools.jini.config.INISet;
import com.sshtools.jini.config.INISet.Scope;

public final class PrettyRemoteProtocol {

	public static final String SOCKET_FILE_NAME = CiMode.enabled() ? "pretty-ci.sock" : "pretty.sock";

	private PrettyRemoteProtocol() {
	}

	public static Path defaultSocketPath() {
		return INISet.getDefaultPathForScope(Scope.USER).resolve("pretty").resolve(SOCKET_FILE_NAME);
	}

	public static String encodeRow(List<String> fields) {
		var result = new StringBuilder();
		for (var i = 0; i < fields.size(); i++) {
			if (i > 0)
				result.append(',');
			result.append(escape(fields.get(i)));
		}
		return result.toString();
	}

	public static List<String> decodeRow(String row) {
		var fields = new ArrayList<String>();
		var field = new StringBuilder();
		var escaped = false;
		for (var i = 0; i < row.length(); i++) {
			var ch = row.charAt(i);
			if (escaped) {
				switch (ch) {
				case 'n' -> field.append('\n');
				case 'r' -> field.append('\r');
				case 't' -> field.append('\t');
				case 'b' -> field.append('\b');
				case 'f' -> field.append('\f');
				case '0' -> field.append('\0');
				case '\\' -> field.append('\\');
				case ',' -> field.append(',');
				case 'u' -> {
					if (i + 4 >= row.length())
						throw new IllegalArgumentException("Incomplete unicode escape");
					var digits = row.substring(i + 1, i + 5);
					try {
						field.append((char) Integer.parseInt(digits, 16));
					} catch (NumberFormatException e) {
						throw new IllegalArgumentException("Invalid unicode escape: \\" + "u" + digits, e);
					}
					i += 4;
				}
				default -> field.append(ch);
				}
				escaped = false;
			} else if (ch == '\\') {
				escaped = true;
			} else if (ch == ',') {
				fields.add(field.toString());
				field.setLength(0);
			} else {
				field.append(ch);
			}
		}
		if (escaped)
			throw new IllegalArgumentException("Incomplete escape sequence");
		fields.add(field.toString());
		return List.copyOf(fields);
	}

	private static String escape(String value) {
		var result = new StringBuilder();
		for (var i = 0; i < value.length(); i++) {
			var ch = value.charAt(i);
			switch (ch) {
			case '\\' -> result.append("\\\\");
			case ',' -> result.append("\\,");
			case '\n' -> result.append("\\n");
			case '\r' -> result.append("\\r");
			case '\t' -> result.append("\\t");
			case '\b' -> result.append("\\b");
			case '\f' -> result.append("\\f");
			case '\0' -> result.append("\\0");
			default -> {
				if (Character.isISOControl(ch)) {
					result.append(String.format("\\u%04x", (int) ch));
				} else {
					result.append(ch);
				}
			}
			}
		}
		return result.toString();
	}
}