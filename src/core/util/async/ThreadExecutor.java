package core.util.async;

import java.util.concurrent.Executors;

public class ThreadExecutor extends AsyncExecutor {
	
	public ThreadExecutor(int threadPoolSize) {
		super(Executors.newFixedThreadPool(threadPoolSize));
	}

	
}


