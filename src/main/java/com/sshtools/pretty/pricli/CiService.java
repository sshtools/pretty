package com.sshtools.pretty.pricli;

import java.net.URI;
import java.time.Duration;
import java.util.Objects;

import com.jadaptive.commandintelligence.sdk.CommandIntelligenceClient;

final class CiService {
	static final URI SERVER = CommandIntelligenceClient.DEFAULT_SERVER;
	static final String KEYCHAIN_SERVICE = "com.jadaptive.pretty.command-intelligence-sdk.v1";
	static final String KEYCHAIN_ACCOUNT = "device-credentials";
	static final Duration APPROVAL_TIMEOUT = Duration.ofMinutes(5);

	private CiService() {
	}

	static CommandIntelligenceClient client() {
		return CommandIntelligenceClient.builder().
				clientId("pretty-ci").
				deviceName("Pretty CI on macOS").
				credentialStore(new KeychainCredentialStore(KEYCHAIN_SERVICE, KEYCHAIN_ACCOUNT)).
				approvalTimeout(APPROVAL_TIMEOUT).
				build();
	}

	static boolean isVerifiedBrowserUrl(URI uri) {
		Objects.requireNonNull(uri, "uri");
		if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getRawUserInfo() != null
				|| uri.getFragment() != null || uri.getPort() != -1 && uri.getPort() != 443) {
			return false;
		}
		if ("api.jadaptive.ai".equalsIgnoreCase(uri.getHost())) {
			return "/device/verify".equals(uri.getPath())
					&& hasQueryParameter(uri.getRawQuery(), "user_code");
		}
		return "relay.jadaptive.cloud".equalsIgnoreCase(uri.getHost())
				&& uri.getRawQuery() == null
				&& Objects.toString(uri.getRawPath(), "").matches("/s/ci/[a-zA-Z0-9_-]{43}");
	}

	private static boolean hasQueryParameter(String query, String name) {
		if (query == null) {
			return false;
		}
		for (var field : query.split("&")) {
			int equals = field.indexOf('=');
			if (equals > 0 && field.substring(0, equals).equals(name)
					&& equals < field.length() - 1) {
				return true;
			}
		}
		return false;
	}
}
