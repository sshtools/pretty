package com.sshtools.pretty.pricli;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.jline.reader.EndOfFileException;
import org.jline.reader.LineReader;
import org.jline.reader.MaskingCallback;
import org.jline.reader.UserInterruptException;

import com.jadaptive.commandintelligence.sdk.AssessmentContext;
import com.jadaptive.commandintelligence.sdk.AssessmentRequest;
import com.jadaptive.commandintelligence.sdk.AssessmentResult;
import com.jadaptive.commandintelligence.sdk.CommandIntelligenceClient;
import com.jadaptive.commandintelligence.sdk.CommandIntelligenceException;
import com.jadaptive.commandintelligence.sdk.Decision;
import com.jadaptive.commandintelligence.sdk.Inspection;
import com.jadaptive.commandintelligence.sdk.InspectionContext;
import com.jadaptive.commandintelligence.sdk.Risk;
import com.jadaptive.commandintelligence.sdk.Usage;
import com.sshtools.pretty.Pretty;

import javafx.application.Platform;

final class CiShell {
	private static final MaskingCallback PRIVATE = new MaskingCallback() {
		@Override
		public String display(String input) {
			return input;
		}

		@Override
		public String history(String input) {
			return null;
		}
	};

	private final PricliShell shell;
	private final PrintWriter out;
	private final String session = UUID.randomUUID().toString();
	private boolean verbose;

	CiShell(PricliShell shell) {
		this.shell = shell;
		out = shell.jline().writer();
	}

	static String clean(String value) {
		return Objects.toString(value, "").replaceAll("[\\p{Cc}\\p{Cf}]", " ");
	}

	private void say(String message) {
		out.println(message);
		out.flush();
	}

	private String read(String prompt) {
		return shell.reader().readLine(prompt, null, PRIVATE, null);
	}

	void run(String action) {
		if (!supported()) {
			say("Pretty CI is available only on macOS.");
			return;
		}
		var reader = shell.reader();
		var restoreEventExpansion = !reader.isSet(LineReader.Option.DISABLE_EVENT_EXPANSION);
		if (restoreEventExpansion) {
			reader.setOpt(LineReader.Option.DISABLE_EVENT_EXPANSION);
		}
		try {
			runSupported(action);
		} finally {
			if (restoreEventExpansion) {
				reader.unsetOpt(LineReader.Option.DISABLE_EVENT_EXPANSION);
			}
		}
	}

	static boolean supported() {
		return System.getProperty("os.name", "").toLowerCase().contains("mac");
	}

	private void runSupported(String action) {
		try (var client = CiService.client()) {
			run(client, action);
		} catch (UserInterruptException | EndOfFileException cancelled) {
			say("Returned to Pricli.");
		} catch (Exception e) {
			say("Pretty CI · " + safeError(e));
		}
	}

	private void run(CommandIntelligenceClient client, String action)
			throws IOException, InterruptedException {
		switch (action) {
		case "register" -> {
			say("Registering Pretty CI · " + CiService.SERVER);
			client.activate(activation -> {
				var uri = activation.verificationUri();
				say("Approve this device in your browser · " + clean(activation.userCode())
						+ "\n" + clean(uri.toString()));
				openBrowser(uri);
			});
			say("Device registered. Enter a command at the ci prompt.");
		}
		case "status" -> {
			var status = client.status();
			if (status.registered()) {
				say("Registered locally · " + status.server() + " · " + clean(status.deviceId()));
			} else {
				say("Not registered locally · " + status.server() + " · use ci register.");
			}
		}
		case "usage" -> say(formatUsage(client.usage(), verbose));
		case "revoke" -> {
			if ("yes".equals(read("Revoke this Pretty CI device? Type yes › "))) {
				client.revoke();
				say("Device revoked.");
			}
		}
		case "" -> {
			say("\033[1;36mCommand Intelligence\033[0m   api.jadaptive.ai");
			say("Assessment only · Commands are sent to the API, never run.");
			say("ci register · ci status · ci usage · ci revoke · :verbose · :exit to Pricli");
			while (true) {
				String line = read("\033[1;36mci ❯\033[0m ");
				if (line.equals("ci")) {
					continue;
				}
				if (Set.of("ci status", "ci register", "ci usage", "ci revoke").contains(line)) {
					run(client, line.substring(3));
					continue;
				}
				if (line.equals(":exit")) {
					return;
				}
				if (line.equals(":verbose")) {
					verbose = !verbose;
					say("Verbose " + verbose);
					continue;
				}
				if (!line.isBlank()) {
					try {
						assess(client, line);
					} catch (IOException e) {
						say("UNRESOLVED · " + safeError(e));
					} catch (RuntimeException e) {
						say("UNRESOLVED · Invalid response or device state.");
					}
				}
			}
		}
		default -> say("ci register · ci status · ci usage · ci revoke · ci");
		}
	}

	private static String safeError(Exception e) {
		if (e instanceof CommandIntelligenceException || e.getMessage() != null
				&& e.getMessage().startsWith("Keychain")) {
			return clean(e.getMessage());
		}
		return "Request failed. Check connectivity, registration and Keychain access. ("
				+ e.getClass().getSimpleName() + ")";
	}

	private void assess(CommandIntelligenceClient client, String command)
			throws IOException, InterruptedException {
		long start = System.nanoTime();
		out.print("\033[2mAssessing…\033[0m");
		out.flush();
		AssessmentResult result;
		try {
			result = client.assess(AssessmentRequest.of(command, session,
					new AssessmentContext(System.getProperty("os.name", "unknown"),
							"zsh", shell.cwd().toString(), false)));
		} finally {
			out.print("\r\033[K");
			out.flush();
		}
		long elapsed = System.nanoTime() - start;

		for (int round = 0; round < 4; round++) {
			if (result.decision() == Decision.INSPECTION_REQUIRED) {
				say("\033[33mINSPECTION REQUIRED\033[0m");
				var material = inspect(result.inspectionRequests());
				if (material.isEmpty()) {
					say("UNRESOLVED · Inspection declined or unavailable.");
					return;
				}
				start = System.nanoTime();
				result = client.inspect(executionId(result), material.get());
				elapsed += System.nanoTime() - start;
				continue;
			}
			if (result.decision() == Decision.APPROVAL_REQUIRED) {
				URI approval = approvalUrl(result);
				say("\033[33mAPPROVAL REQUIRED\033[0m\n" + clean(approval.toString()));
				openBrowser(approval);
				start = System.nanoTime();
				result = client.awaitApproval(result.started().orElseThrow(() ->
						new CommandIntelligenceException("Approval response omitted its execution identifier.", -1)),
						CiService.APPROVAL_TIMEOUT);
				elapsed += System.nanoTime() - start;
				continue;
			}
			say(format(result, elapsed / 1_000_000, verbose));
			return;
		}
		say("UNRESOLVED · Assessment required too many follow-up steps.");
	}

	static String format(AssessmentResult result, long ms, boolean verbose) {
		var risk = result.risk() == null ? Risk.UNKNOWN : result.risk();
		var decision = result.decision() == Decision.ALLOW || result.decision() == Decision.DENY
				? result.decision() : Decision.UNRESOLVED;
		int colour = switch (risk) {
		case LOW -> 32;
		case MEDIUM -> 33;
		default -> 31;
		};
		var text = new StringBuilder("\033[1;" + colour + "m" + risk + "\033[0m   \033[1;"
				+ (decision == Decision.ALLOW ? 32 : 31) + "m" + decision + "\033[0m");
		if (!clean(result.classificationReason()).isBlank()) {
			text.append("\n").append(clean(result.classificationReason()));
		}
		if (!clean(result.reason()).isBlank()
				&& !Objects.equals(result.reason(), result.classificationReason())) {
			text.append("\n").append(clean(result.reason()));
		}
		if (verbose) {
			appendDetail(text, "source", clean(result.classificationSource()));
			appendDetail(text, "credits", Long.toString(result.creditsUsed()));
			appendDetail(text, "latency", ms + " ms");
			appendDetail(text, "policyId", clean(result.policyId()));
			appendDetail(text, "policyVersion", clean(result.policyVersion()));
			appendDetail(text, "classifierVersion", clean(result.classifierVersion()));
			appendDetail(text, "executionId", clean(result.executionId()));
		}
		return text.append("\n\033[0m").toString();
	}

	private static void appendDetail(StringBuilder text, String name, String value) {
		text.append("\n\033[2m").append(name).append(" · ")
				.append(value.isBlank() ? "—" : value).append("\033[0m");
	}

	static String formatUsage(Usage usage, boolean verbose) {
		var text = new StringBuilder("Credits used · " + usage.creditsUsed());
		if (usage.creditsLimit() >= 0) {
			text.append(" / ").append(usage.creditsLimit());
		}
		if (usage.creditsRemaining() >= 0) {
			text.append("\nRemaining · ").append(usage.creditsRemaining());
		}
		if (!clean(usage.period()).isBlank()) {
			text.append("\nPeriod · ").append(clean(usage.period()));
		}
		if (verbose) {
			usage.additionalFields().forEach((name, value) ->
					text.append("\n").append(clean(name)).append(" · ").append(clean(value)));
		}
		return text.toString();
	}

	private static URI approvalUrl(AssessmentResult result) throws IOException {
		try {
			var uri = URI.create(Objects.requireNonNull(result.approvalUrl(),
					"Approval response omitted a URL."));
			if (CiService.isVerifiedBrowserUrl(uri)) {
				return uri;
			}
		} catch (IllegalArgumentException | NullPointerException e) {
			throw new CommandIntelligenceException("Approval response contained an unsafe URL.", -1);
		}
		throw new CommandIntelligenceException("Approval response contained an unsafe URL.", -1);
	}

	private static String executionId(AssessmentResult result) throws IOException {
		return result.started().orElseThrow(() ->
				new CommandIntelligenceException("Assessment response omitted its execution identifier.", -1))
				.executionId();
	}

	private void openBrowser(URI uri) {
		if (!CiService.isVerifiedBrowserUrl(uri)) {
			throw new IllegalArgumentException("Refusing to open an unverified Command Intelligence URL.");
		}
		Platform.runLater(() ->
				Pretty.getInstance().getFXApp().getHostServices().showDocument(uri.toString()));
	}

	private Optional<InspectionContext> inspect(List<Inspection> requests) throws IOException {
		if (requests.isEmpty() || requests.size() > 16) {
			return Optional.empty();
		}
		String workingDirectory = null;
		var scriptContents = new LinkedHashMap<String, String>();
		var aliases = new LinkedHashMap<String, String>();
		var shellFunctions = new LinkedHashMap<String, String>();
		var executablePaths = new LinkedHashMap<String, String>();
		boolean supplied = false;
		for (var request : requests) {
			String type = clean(request.type());
			String name = clean(request.name());
			say(type + " · " + name + " · " + clean(request.reason()));
			if ("WORKING_DIRECTORY".equals(type)) {
				if ("yes".equals(read("Send " + clean(shell.cwd().toString()) + "? Type yes › "))) {
					workingDirectory = shell.cwd().toString();
					supplied = true;
				}
				continue;
			}
			Map<String, String> target = switch (type) {
			case "SCRIPT_CONTENT" -> scriptContents;
			case "SHELL_ALIAS" -> aliases;
			case "SHELL_FUNCTION" -> shellFunctions;
			case "EXECUTABLE_PATH" -> executablePaths;
			default -> null;
			};
			if (target == null || name.isBlank()) {
				continue;
			}
			String value;
			if ("SCRIPT_CONTENT".equals(type)) {
				Path root = shell.cwd().toRealPath();
				Path file = root.resolve(name).normalize();
				if (!file.startsWith(root) || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)
						|| !file.toRealPath().startsWith(root) || root.getParent() == null
						|| Files.isHidden(file)) {
					continue;
				}
				if (!"yes".equals(read("Send local file " + clean(file.toString())
						+ " to API? Type yes › "))) {
					continue;
				}
				try (var in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
					byte[] bytes = in.readNBytes(262145);
					if (bytes.length > 262144) {
						continue;
					}
					value = new String(bytes, StandardCharsets.UTF_8);
					if (value.indexOf(0) >= 0) {
						continue;
					}
				}
			} else {
				value = read("Enter value to send or leave blank to skip › ");
				if (value.isBlank()) {
					continue;
				}
			}
			target.put(request.name(), value);
			supplied = true;
		}
		return supplied ? Optional.of(new InspectionContext(workingDirectory, scriptContents,
				aliases, shellFunctions, executablePaths)) : Optional.empty();
	}
}
