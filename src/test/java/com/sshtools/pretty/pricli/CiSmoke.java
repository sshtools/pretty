package com.sshtools.pretty.pricli;

import java.net.URI;
import java.time.Instant;
import java.util.List;

import com.jadaptive.commandintelligence.sdk.AssessmentResult;
import com.jadaptive.commandintelligence.sdk.Credentials;
import com.jadaptive.commandintelligence.sdk.Decision;
import com.jadaptive.commandintelligence.sdk.Risk;
import com.jadaptive.commandintelligence.sdk.Usage;
import com.sshtools.pretty.CiMode;
import com.sshtools.pretty.PrettyRemoteProtocol;

public class CiSmoke {
	public static void main(String[] args) throws Exception {
		var denied = result(Decision.DENY, Risk.HIGH, "Reason\033[2J", "demo");
		var output = CiShell.format(denied, 30, true);
		if (!output.contains("HIGH") || !output.contains("DENY") || output.contains("\033[2J")
				|| !output.contains("demo") || !output.contains("credits · 7")
				|| !output.contains("latency · 30 ms")) {
			throw new AssertionError(output);
		}
		if (!CiShell.format(result(Decision.UNRESOLVED, Risk.UNKNOWN, null, null), 1, false)
				.contains("UNRESOLVED")) {
			throw new AssertionError();
		}

		var credentials = new Credentials("device", "access", "refresh", "{\"kty\":\"EC\"}",
				Instant.parse("2030-01-02T03:04:05Z"));
		if (!KeychainCredentialStore.decode(KeychainCredentialStore.encode(credentials)).equals(credentials)) {
			throw new AssertionError("Credential round trip failed.");
		}
		if (CiService.KEYCHAIN_SERVICE.equals("com.jadaptive.pretty-ci.device")) {
			throw new AssertionError("Legacy Keychain service is still in use.");
		}
		if (!CiService.APPROVAL_TIMEOUT.equals(java.time.Duration.ofMinutes(5))) {
			throw new AssertionError("Approval timeout does not match the server.");
		}

		if (CiMode.enabled()) {
			assertMode("Pretty CI", "pretty-ci", "com.jadaptive.PrettyCI", "pretty-ci.sock");
		} else {
			assertMode("Pretty", "pretty", "com.sshtools.Pretty", "pretty.sock");
		}

		assertUrl("https://api.jadaptive.ai/device/verify?user_code=ABCD", true);
		assertUrl("https://api.jadaptive.ai/device/verify?source=x&user_code=ABCD", true);
		var approvalPath = "/s/ci/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA";
		assertUrl("https://relay.jadaptive.cloud" + approvalPath, true);
		assertUrl("https://relay.jadaptive.cloud" + approvalPath + "?source=approval", false);
		assertUrl("https://relay.jadaptive.cloud" + approvalPath.substring(0, approvalPath.length() - 1),
				false);
		assertUrl("https://relay.jadaptive.cloud" + approvalPath + "A", false);
		assertUrl("https://relay.jadaptive.cloud/s/ci/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA.",
				false);
		assertUrl("https://relay.jadaptive.cloud/s/ci/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA%41",
				false);
		assertUrl("http://api.jadaptive.ai/device/verify?user_code=ABCD", false);
		assertUrl("https://api.jadaptive.ai.example/device/verify?user_code=ABCD", false);
		assertUrl("https://api.jadaptive.ai/device/verify?user_code=ABCD#fragment", false);
		assertUrl("https://relay.jadaptive.cloud/s/not-ci/approval-1", false);

		var usage = CiShell.formatUsage(new Usage(9, 100, 91, "monthly", java.util.Map.of("reset", "soon")),
				true);
		if (!usage.contains("9 / 100") || !usage.contains("91") || !usage.contains("reset")) {
			throw new AssertionError(usage);
		}
		System.out.println("PASS display, sanitisation, SDK credentials, browser URL allowlist and usage");
	}

	private static AssessmentResult result(Decision decision, Risk risk, String reason, String policy) {
		return new AssessmentResult(decision, risk, "complete", "execution-1", "request-1",
				reason, reason, "classifier", policy, "1", "2", List.of(), 7, null, null);
	}

	private static void assertUrl(String value, boolean expected) {
		if (CiService.isVerifiedBrowserUrl(URI.create(value)) != expected) {
			throw new AssertionError(value);
		}
	}

	private static void assertMode(String title, String configuration, String appId, String socket) {
		if (!CiMode.applicationName().equals(title)
				|| !CiMode.configurationApplicationId().equals(configuration)
				|| !CiMode.toolboxApplicationId().equals(appId)
				|| !PrettyRemoteProtocol.SOCKET_FILE_NAME.equals(socket)) {
			throw new AssertionError("Wrong stock/private mode values.");
		}
	}
}
