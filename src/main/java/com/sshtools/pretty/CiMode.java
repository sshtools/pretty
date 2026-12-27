package com.sshtools.pretty;

public final class CiMode {

	private static final String PROPERTY = "pretty.ci.demo";

	private CiMode() {
	}

	public static boolean enabled() {
		return Boolean.getBoolean(PROPERTY);
	}

	public static String applicationName() {
		return enabled() ? "Pretty CI" : "Pretty";
	}

	public static String configurationApplicationId() {
		return enabled() ? "pretty-ci" : "pretty";
	}

	public static String toolboxApplicationId() {
		return enabled() ? "com.jadaptive.PrettyCI" : Pretty.STOCK_TOOLBOX_APP_ID;
	}
}
