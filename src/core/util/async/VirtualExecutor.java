package core.util.async;

import java.util.concurrent.Executors;

public class VirtualExecutor extends AsyncExecutor {

	public VirtualExecutor() {
		super(Executors.newVirtualThreadPerTaskExecutor());
	}
	
}
