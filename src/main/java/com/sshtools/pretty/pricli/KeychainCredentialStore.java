package com.sshtools.pretty.pricli;

import java.io.IOException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Optional;

import com.github.javakeyring.BackendNotSupportedException;
import com.github.javakeyring.Keyring;
import com.github.javakeyring.PasswordAccessException;
import com.jadaptive.commandintelligence.sdk.CredentialStore;
import com.jadaptive.commandintelligence.sdk.Credentials;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

final class KeychainCredentialStore implements CredentialStore {
	private static final ObjectMapper JSON = new ObjectMapper();
	private final String service;
	private final String account;

	KeychainCredentialStore(String service, String account) {
		this.service = service;
		this.account = account;
	}

	@Override
	public Optional<Credentials> load() throws IOException {
		try (var keyring = open()) {
			return Optional.of(decode(keyring.getPassword(service, account)));
		} catch (PasswordAccessException e) {
			return Optional.empty();
		} catch (IOException e) {
			throw e;
		} catch (Exception e) {
			throw new IOException("Could not close the Command Intelligence Keychain backend.", e);
		}
	}

	@Override
	public void save(Credentials credentials) throws IOException {
		try (var keyring = open()) {
			keyring.setPassword(service, account, encode(credentials));
		} catch (PasswordAccessException e) {
			throw new IOException("Could not store Command Intelligence credentials in Keychain.", e);
		} catch (IOException e) {
			throw e;
		} catch (Exception e) {
			throw new IOException("Could not close the Command Intelligence Keychain backend.", e);
		}
	}

	@Override
	public void delete() throws IOException {
		try (var keyring = open()) {
			keyring.deletePassword(service, account);
		} catch (PasswordAccessException e) {
			throw new IOException("Could not remove Command Intelligence credentials from Keychain.", e);
		} catch (IOException e) {
			throw e;
		} catch (Exception e) {
			throw new IOException("Could not close the Command Intelligence Keychain backend.", e);
		}
	}

	static String encode(Credentials credentials) throws IOException {
		var values = new LinkedHashMap<String, String>();
		values.put("deviceId", credentials.deviceId());
		values.put("accessToken", credentials.accessToken());
		values.put("refreshToken", credentials.refreshToken());
		values.put("privateKeyJwk", credentials.privateKeyJwk());
		values.put("accessTokenExpiresAt", credentials.accessTokenExpiresAt().toString());
		try {
			return JSON.writeValueAsString(values);
		} catch (Exception e) {
			throw new IOException("Could not encode Command Intelligence credentials.", e);
		}
	}

	static Credentials decode(String json) throws IOException {
		try {
			var value = JSON.readTree(json);
			return new Credentials(required(value, "deviceId"), required(value, "accessToken"),
					required(value, "refreshToken"), required(value, "privateKeyJwk"),
					Instant.parse(required(value, "accessTokenExpiresAt")));
		} catch (Exception e) {
			throw new IOException("Stored Command Intelligence credentials are invalid.", e);
		}
	}

	private static String required(JsonNode value, String name) {
		var field = value.path(name);
		if (!field.isValueNode() || field.asString("").isBlank()) {
			throw new IllegalArgumentException("Missing " + name);
		}
		return field.asString();
	}

	private static Keyring open() throws IOException {
		try {
			return Keyring.create();
		} catch (BackendNotSupportedException e) {
			throw new IOException("Keychain is unavailable for Command Intelligence credentials.", e);
		}
	}
}
