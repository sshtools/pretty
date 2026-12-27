
import com.sshtools.pretty.uri.DocumentURIProcessor;
import com.sshtools.pretty.uri.MountURIProcessor;
import com.sshtools.pretty.uri.URIProcessor;
open module com.sshtools.pretty {
	exports com.sshtools.pretty;
	exports com.sshtools.pretty.pricli;
	requires transitive org.slf4j;
	requires static uk.co.bithatch.nativeimage.annotations;
	requires static org.freedesktop.dbus;
	requires org.freedesktop.dbus.transport.jre;
	requires javafx.fxml;
//	requires transitive purejavacomm;
	requires com.sshtools.pty4j;
//	requires pty4j;
	requires transitive com.sshtools.terminal.vt.javafx;
	requires transitive com.sshtools.terminal.xyzmodem;
	requires transitive com.sshtools.terminal.vt52; 
	requires transitive com.sshtools.terminal.vt100;
	requires transitive com.sshtools.terminal.vt200;
	requires transitive com.sshtools.terminal.vt300;
	requires transitive com.sshtools.terminal.vt400;
	requires transitive com.sshtools.terminal.vt500;
	requires transitive com.sshtools.terminal.xterm;
	requires transitive com.sshtools.terminal.kitty;
	requires transitive com.sshtools.terminal.iterm2;
	requires transitive com.sshtools.terminal.regis;
	
	requires jdk.crypto.cryptoki;
	
	requires transitive java.prefs;
	requires transitive com.sshtools.jini.config; 
	requires com.sshtools.jaul;
	requires transitive com.sshteam.lib.hsm; 
	requires transitive com.sshtools.jajafx; 
	requires transitive com.sshtools.synergy.client;
	requires org.controlsfx.controls;
	requires org.kordamp.ikonli.javafx;
	requires org.kordamp.ikonli.fontawesome5;
	requires transitive org.jline.terminal;
	requires transitive org.jline.reader;
	requires info.picocli.shell.jline3; 
	requires info.picocli;
	requires transitive org.jline.console;
	requires transitive org.jline.builtins;
	requires org.jline.style;
	requires org.cryptomator.jfuse.api;
	requires tools.jackson.databind;
//	requires com.sshtools.terminal.fonts;
//	requires transitive org.jfxtras.styles.jmetro;


	requires com.sshtools.twoslices;
	requires com.sshtools.agent;
	requires transitive me.tongfei.progressbar;
	requires org.scenicview.scenicview;
	requires java.scripting;
	requires java.keyring;
	requires com.jadaptive.commandintelligence.sdk;
	requires com.gluonhq.emoji;
	requires com.gluonhq.emoji.offline;
	requires transitive com.sshtools.jajafx.updateable;
	requires com.sshtools.terminal.fonts;
	requires com.sshtools.terminal.audio;
	requires com.sshtools.terminal.tektronix;
	requires serial.ffm;
	requires com.sshteam.lib;
	requires com.jadaptive.hsm;
	requires org.jline.nativ;
	requires org.jline.terminal.ffm;
	
	uses URIProcessor;
	
	provides URIProcessor with DocumentURIProcessor, MountURIProcessor;
}