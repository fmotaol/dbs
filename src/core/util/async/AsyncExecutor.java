package core.util.async;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;

public abstract class AsyncExecutor {

	protected final ExecutorService service;

	protected AsyncExecutor(ExecutorService service) {
		this.service = service;
	}

	public void run(Runnable r) {
		service.submit(r);
	}

	public <T> Future<T> call(Callable<T> c) {
		return service.submit(c);
	}

	public void shutdown() {
		service.shutdown();
	}
	
}