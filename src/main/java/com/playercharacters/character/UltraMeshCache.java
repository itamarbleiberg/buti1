package com.playercharacters.character;

import com.playercharacters.PlayerCharactersClient;
import com.playercharacters.character.CharacterModel.UltraStatus;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.FutureTask;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;

/** One lazy slot on each library root. Only CPU data crosses threads. Neither switching LOD nor observing
 * readiness needs a map lookup, allocation or lock on the usual pending, ready and unavailable paths. */
final class UltraMeshCache {
	private static final ThreadPoolExecutor WORKER = new ThreadPoolExecutor(0, 1, 30, TimeUnit.SECONDS, new ArrayBlockingQueue<>(32),
		Thread.ofPlatform().daemon().name("Player Characters Ultra meshes").factory());
	private static final Object LOCK = new Object(); // Protects jobs and residency; never held during I/O or baking.
	private static final int MAX_READY = 24;
	// 32 floats + 4 colors per newly packed quad. 96 MiB of resident payload fits all 11 bundled sets (661,416 quads).
	private static final int MAX_RETAINED_QUADS = 96 * 1024 * 1024 / 144;
	private static final Set<UltraMeshCache> RESIDENT = new HashSet<>();
	private static int retainedQuads;
	private static final long IDLE_GRACE = TimeUnit.SECONDS.toNanos(2);
	private static final long RETRY_DELAY = TimeUnit.SECONDS.toNanos(2);

	record Baked(CharacterModel model, int allocatedQuads) {}
	private record View(UltraStatus status, @Nullable CharacterModel mesh, int revision, long retryAfter) {}
	private static final View NEW = new View(UltraStatus.UNREQUESTED, null, 0, 0);

	private final ModelCharacterLoader.UltraSource source;
	private volatile View view = NEW;
	private volatile long lastUse;
	private int requiredQuads = 1; // Under LOCK: minimum until baked, then the actual charge, even if admission is deferred.
	private @Nullable FutureTask<Void> job; // Under LOCK; only the current ticket may publish.
	private boolean retired; // An obsolete library generation cannot be re-enabled by a concurrent downgrade/disconnect.

	UltraMeshCache(ModelCharacterLoader.UltraSource source) {
		this.source = source;
	}

	int revision() { return this.view.revision; }
	UltraStatus status() { return this.view.status; }

	CharacterModel near(CharacterModel root) {
		View v = this.view;
		if (v.mesh != null) {
			long now = System.nanoTime();
			if (now - this.lastUse < IDLE_GRACE) {
				this.lastUse = now;
			} else {
				// A returning draw and a worker reclaiming this idle slot must agree on who got it.
				synchronized (LOCK) {
					if (this.view != v) { return root; }
					this.lastUse = System.nanoTime();
				}
			}
			return v.mesh;
		}
		if (v.status == UltraStatus.UNREQUESTED && (v.retryAfter == 0 || System.nanoTime() - v.retryAfter >= 0)) {
			this.request(root, v);
		}
		return root;
	}

	private void request(CharacterModel root, View expected) {
		synchronized (LOCK) {
			if (this.view != expected || !this.admitOrDefer(false)) {
				return;
			}
			View ticket = new View(UltraStatus.LOADING, null, expected.revision, 0);
			this.view = ticket;
			this.job = new FutureTask<>(() -> { this.load(root, ticket); return null; });
			try {
				WORKER.execute(this.job);
			} catch (RejectedExecutionException full) {
				// Transient pressure is not an asset failure. Never run a rejected job on the renderer.
				this.retryLater();
			}
		}
	}

	private void load(CharacterModel root, View ticket) {
		synchronized (LOCK) {
			// Earlier jobs may have filled the cache while this one was queued. Check before opening any files.
			if (this.view != ticket || !this.admitOrDefer(false)) { return; }
		}
		Baked result = null;
		try {
			result = this.source.load(root, () -> this.view != ticket);
		} catch (IOException | RuntimeException e) {
			if (this.view == ticket) {
				PlayerCharactersClient.LOGGER.warn("Keeping High geometry for {}: {}", this.source.folder(), e.toString());
			}
		}
		synchronized (LOCK) {
			if (this.view != ticket) {
				return; // Canceled, even if quality switched away and back while we were running.
			}
			this.job = null;
			if (result == null) {
				this.view = new View(UltraStatus.UNAVAILABLE, null, ticket.revision, 0);
				return;
			}
			this.requiredQuads = result.allocatedQuads;
			if (!this.admitOrDefer(true)) { return; }
			RESIDENT.add(this);
			retainedQuads += this.requiredQuads;
			this.lastUse = System.nanoTime();
			this.view = new View(UltraStatus.READY, result.model, ticket.revision + 1, 0);
		}
	}

	private boolean fits(int otherSlots, int otherQuads) {
		return otherSlots < MAX_READY && otherQuads + this.requiredQuads <= MAX_RETAINED_QUADS;
	}

	/** Under LOCK. Test both budgets against recently drawn meshes first. Only a finished bake may reclaim
	 * idle residents, oldest first, and only if reclaiming them will actually admit the contender. */
	private boolean admitOrDefer(boolean reclaim) {
		if (this.fits(RESIDENT.size(), retainedQuads)) { return true; }
		long now = System.nanoTime();
		int active = 0, activeQuads = 0;
		var idle = reclaim ? new ArrayList<UltraMeshCache>() : null;
		for (UltraMeshCache slot : RESIDENT) {
			if (now - slot.lastUse < IDLE_GRACE) {
				active++;
				activeQuads += slot.requiredQuads;
			} else if (idle != null) {
				idle.add(slot);
			}
		}
		if (!this.fits(active, activeQuads)) {
			this.retryLater();
			return false;
		}
		if (idle != null) {
			idle.sort(Comparator.comparingLong(slot -> slot.lastUse - now));
			for (UltraMeshCache slot : idle) {
				slot.discard(UltraStatus.UNREQUESTED, now + RETRY_DELAY);
				if (this.fits(RESIDENT.size(), retainedQuads)) { break; }
			}
		}
		return true;
	}

	private void retryLater() {
		this.job = null;
		this.view = new View(UltraStatus.UNREQUESTED, null, this.view.revision, System.nanoTime() + RETRY_DELAY);
	}

	void release(boolean retire) {
		synchronized (LOCK) {
			if (this.retired) { return; }
			this.retired = retire;
			this.discard(retire ? UltraStatus.UNAVAILABLE : UltraStatus.UNREQUESTED, 0);
			this.requiredQuads = 1; // Explicit invalidation: a changed companion may now fit.
			if (this.job != null) {
				// Cooperative cancel: interrupting NIO in a mod's shared ZipFS can close its archive channel.
				this.job.cancel(false);
				WORKER.remove(this.job);
				this.job = null;
			}
		}
	}

	private void discard(UltraStatus status, long retryAfter) {
		boolean removed = RESIDENT.remove(this);
		if (removed) { retainedQuads -= this.requiredQuads; }
		this.view = new View(status, null, this.view.revision + (removed ? 1 : 0), retryAfter);
	}
}
