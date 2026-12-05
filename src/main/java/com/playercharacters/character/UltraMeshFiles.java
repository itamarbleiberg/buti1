package com.playercharacters.character;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.InterruptedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.function.BooleanSupplier;
import java.util.zip.GZIPInputStream;
import org.jspecify.annotations.Nullable;

/** Worker-only I/O. Do not install, enumerate, open, or fingerprint companions when the library is loaded. */
final class UltraMeshFiles {
	private static final int MAX_OBJ_BYTES = 48 * 1024 * 1024, MAX_GZIP_BYTES = 16 * 1024 * 1024;

	private UltraMeshFiles() {}

	static ModelCharacterLoader.@Nullable Obj read(ModelCharacterLoader.UltraSource source, BooleanSupplier canceled) throws IOException {
		Path folder = source.folder();
		Path custom = folder.resolve("ultra.obj");
		BasicFileAttributes attrs;
		try {
			attrs = Files.readAttributes(custom, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
		} catch (NoSuchFileException missing) {
			CharacterLibrary.StockModel stock = CharacterLibrary.bundledUltra(folder);
			return stock != null && source.matchesLoadedBase(stock, canceled) ? parse(stock.detail(), true, canceled) : null;
		}
		if (!attrs.isRegularFile()) {
			throw new IOException("ultra.obj is not a regular file");
		}
		return parse(custom, false, canceled); // Explicit override, including on an edited built-in. Never mask an invalid one with stock.
	}

	private static ModelCharacterLoader.Obj parse(Path file, boolean gzip, BooleanSupplier canceled) throws IOException {
		int diskLimit = gzip ? MAX_GZIP_BYTES : MAX_OBJ_BYTES;
		if (Files.size(file) > diskLimit) {
			throw new IOException(file.getFileName() + " exceeds " + diskLimit + " bytes");
		}
		// ZipFS does not support NOFOLLOW_LINKS for opening a packaged resource.
		try (InputStream disk = gzip ? Files.newInputStream(file) : Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS);
			InputStream limited = new Bounded(disk, diskLimit, canceled, !gzip);
			InputStream plain = gzip ? new Bounded(new GZIPInputStream(limited), MAX_OBJ_BYTES, canceled, true) : limited;
			BufferedReader reader = new BufferedReader(new InputStreamReader(plain, StandardCharsets.UTF_8.newDecoder()))) {
			return ModelCharacterLoader.Obj.parse(reader, file.getFileName().toString(), true, canceled);
		}
	}

	/** Read at most one byte past the limit to distinguish EOF from silent truncation. Handles growth and gzip expansion. */
	private static final class Bounded extends InputStream {
		private final InputStream input;
		private final BooleanSupplier canceled;
		private final boolean text;
		private int remaining, lineBytes;

		Bounded(InputStream input, int limit, BooleanSupplier canceled, boolean text) {
			this.input = input;
			this.remaining = limit;
			this.canceled = canceled;
			this.text = text;
		}

		// Enforce this before BufferedReader.readLine can allocate a giant String for a no-newline file.
		private void checkLine(int b) throws IOException {
			if (b == '\n' || b == '\r') { this.lineBytes = 0; }
			else if (++this.lineBytes > 64 * 1024) { throw new IOException("Ultra OBJ line exceeds 64 KiB"); }
		}

		private int count(int n) throws IOException {
			if (this.canceled.getAsBoolean()) { throw new InterruptedIOException(); }
			if (n > this.remaining) { throw new IOException("Ultra OBJ exceeds byte limit"); }
			if (n > 0) { this.remaining -= n; }
			return n;
		}

		@Override public int read(byte[] b, int off, int len) throws IOException {
			int n = this.count(this.input.read(b, off, Math.min(len, this.remaining + 1)));
			if (this.text) {
				for (int i = 0; i < n; i++) { this.checkLine(b[off + i]); }
			}
			return n;
		}

		@Override public int read() throws IOException {
			int b = this.input.read();
			this.count(b == -1 ? -1 : 1);
			if (this.text && b != -1) { this.checkLine(b); }
			return b;
		}

		@Override public void close() throws IOException { this.input.close(); }
	}
}
