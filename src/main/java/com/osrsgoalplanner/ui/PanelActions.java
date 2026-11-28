package com.osrsgoalplanner.ui;

import com.osrsgoalplanner.domain.GoalType;
import com.osrsgoalplanner.domain.SwapOption;
import java.util.List;

/**
 * What the panel can ask the plugin to do. Implementations hop to the client thread as needed.
 */
public interface PanelActions
{
	void start(int index);

	void complete(int index);

	void skip(int index, boolean useToken);

	List<SwapOption> swapOptions(int index);

	void swap(int index, SwapOption option);

	void claimReward(String name);

	void addGoal(GoalType type, String name, String key, long target);

	void removeGoal(String id);
}
