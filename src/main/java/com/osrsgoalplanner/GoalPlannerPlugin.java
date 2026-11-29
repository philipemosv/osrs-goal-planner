package com.osrsgoalplanner;

import com.google.inject.Provides;
import com.osrsgoalplanner.domain.AchievementEngine;
import com.osrsgoalplanner.domain.ActionResult;
import com.osrsgoalplanner.domain.ActiveSession;
import com.osrsgoalplanner.domain.ActivityNames;
import com.osrsgoalplanner.domain.BurnoutAdvisor;
import com.osrsgoalplanner.domain.ChatParser;
import com.osrsgoalplanner.domain.CustomReward;
import com.osrsgoalplanner.domain.DayNames;
import com.osrsgoalplanner.domain.GameSnapshot;
import com.osrsgoalplanner.domain.Goal;
import com.osrsgoalplanner.domain.GoalProgress;
import com.osrsgoalplanner.domain.GoalProgressCalculator;
import com.osrsgoalplanner.domain.GoalSeeds;
import com.osrsgoalplanner.domain.GoalType;
import com.osrsgoalplanner.domain.GpValuation;
import com.osrsgoalplanner.domain.PlannedSession;
import com.osrsgoalplanner.domain.PlannerService;
import com.osrsgoalplanner.domain.PlannerState;
import com.osrsgoalplanner.domain.SessionRecord;
import com.osrsgoalplanner.domain.SessionType;
import com.osrsgoalplanner.domain.SwapOption;
import com.osrsgoalplanner.domain.WeeklySchedule;
import com.osrsgoalplanner.ui.GoalPlannerPanel;
import com.osrsgoalplanner.ui.Icons;
import com.osrsgoalplanner.ui.PanelActions;
import com.osrsgoalplanner.ui.PanelModel;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.StatChanged;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.Notifier;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatMessageBuilder;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.infobox.InfoBoxManager;
import net.runelite.client.util.Text;
import net.runelite.http.api.item.ItemPrice;

/**
 * Game integration: turns RuneLite events into domain calls and renders the result. Read-only towards the game:
 * it never sends input, menu actions or chat.
 */
@Slf4j
@PluginDescriptor(
	name = "Burnout-Free Planner",
	description = "Agenda semanal anti-burnout, objetivos com progresso automático, streak e recompensas",
	tags = {"goals", "planner", "schedule", "burnout", "progress"}
)
public class GoalPlannerPlugin extends Plugin implements PanelActions
{
	private static final int PANEL_REFRESH_TICKS = 3;
	private static final int HEARTBEAT_SAVE_TICKS = 100; // about a minute

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private GoalPlannerConfig config;

	@Inject
	private PlannerStore store;

	@Inject
	private ItemManager itemManager;

	@Inject
	private Notifier notifier;

	@Inject
	private ChatMessageManager chatMessageManager;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private InfoBoxManager infoBoxManager;

	private GoalPlannerPanel panel;
	private NavigationButton navButton;
	private SessionTimerInfoBox infoBox;

	// All of the following are only touched on the client thread.
	private PlannerService planner;
	private GameSnapshot snapshot = new GameSnapshot();
	private boolean needsInitialRead;
	private boolean questsDirty;
	private boolean panelDirty;
	private int ticksSinceRefresh;
	private int ticksSinceHeartbeatSave;
	private LocalDate lastDay;
	private int lastRegion = -1;

	@Override
	protected void startUp()
	{
		panel = new GoalPlannerPanel(this);
		navButton = NavigationButton.builder()
			.tooltip("Burnout-Free Planner")
			.icon(Icons.target(16))
			.priority(7)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navButton);
		clientThread.invokeLater(this::loadProfile);
	}

	@Override
	protected void shutDown()
	{
		clientToolbar.removeNavigation(navButton);
		removeInfoBox();
		panel.shutdown();
		clientThread.invokeLater(() ->
		{
			save();
			planner = null;
			snapshot = new GameSnapshot();
		});
	}

	@Provides
	GoalPlannerConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(GoalPlannerConfig.class);
	}

	// ------------------------------------------------------------------ lifecycle

	private void loadProfile()
	{
		if (!store.hasProfile())
		{
			planner = null;
			refreshPanel();
			return;
		}
		PlannerState state = store.loadState();
		planner = new PlannerService(state, buildSchedule());
		snapshot = new GameSnapshot();
		store.loadSnapshot(snapshot);
		planner.prune(today());
		if (planner.pauseAfterLoad(System.currentTimeMillis()))
		{
			save();
		}
		lastDay = today();
		needsInitialRead = client.getGameState() == GameState.LOGGED_IN;
		refreshPanel();
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged e)
	{
		loadProfile();
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged e)
	{
		if (e.getGameState() == GameState.LOGGED_IN)
		{
			needsInitialRead = true;
		}
		else if (e.getGameState() == GameState.LOGIN_SCREEN)
		{
			if (planner != null && planner.getActive() != null)
			{
				planner.getActive().pause(System.currentTimeMillis());
			}
			save();
			refreshPanel();
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged e)
	{
		// Our own RSProfile data saves land in the same group; only user settings need a refresh.
		if (!GoalPlannerConfig.GROUP.equals(e.getGroup()) || PlannerStore.isDataKey(e.getKey()))
		{
			return;
		}
		clientThread.invokeLater(() ->
		{
			if (planner != null)
			{
				planner.setSchedule(buildSchedule());
			}
			refreshPanel();
		});
	}

	@Subscribe
	public void onGameTick(GameTick e)
	{
		if (planner == null)
		{
			return;
		}
		LocalDate today = today();
		if (!today.equals(lastDay))
		{
			lastDay = today;
			planner.prune(today);
			panelDirty = true;
		}
		if (needsInitialRead)
		{
			needsInitialRead = false;
			initialRead();
		}
		if (questsDirty)
		{
			questsDirty = false;
			readQuests();
			panelDirty = true;
		}
		trackRegion();
		heartbeat();
		checkActiveSession();
		updateInfoBox();

		if (panelDirty && ++ticksSinceRefresh >= PANEL_REFRESH_TICKS)
		{
			refreshPanel();
		}
	}

	private void initialRead()
	{
		for (Skill skill : trackedSkills())
		{
			snapshot.getSkillLevels().put(skill.name(), client.getRealSkillLevel(skill));
			snapshot.getSkillXp().put(skill.name(), (long) client.getSkillExperience(skill));
		}
		readQuests();
		planner.seedGoalsIfNeeded(skillNames(), ItemID.INFERNAL_CAPE + "," + ItemID.INFERNAL_CAPE_TROUVER);
		evaluateAchievements();

		if (planner.getActive() != null && planner.getActive().isPaused())
		{
			chat("Burnout-Free Planner: sua sessão está pausada. Clique em Retomar quando estiver pronto.");
		}

		LocalDate today = today();
		PlannerState state = planner.getState();
		if (config.restDayHint() && planner.isRestDay(today) && !today.toString().equals(state.getRestWarnedDate()))
		{
			state.setRestWarnedDate(today.toString());
			chat("Hoje é dia de descanso. Tudo bem jogar um pouco, mas sem metas nem pressão.");
		}
		save();
		refreshPanel();
	}

	// ------------------------------------------------------------------ game data

	@Subscribe
	public void onStatChanged(StatChanged e)
	{
		Skill skill = e.getSkill();
		if (planner == null || !isTracked(skill))
		{
			return;
		}
		Integer old = snapshot.getSkillLevels().put(skill.name(), e.getLevel());
		snapshot.getSkillXp().put(skill.name(), (long) e.getXp());
		if (old != null && old != e.getLevel())
		{
			evaluateAchievements();
			save();
		}
		panelDirty = true;
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged e)
	{
		if (planner == null)
		{
			return;
		}
		int id = e.getContainerId();
		if (id == InventoryID.BANK)
		{
			snapshot.setBank(toMap(e.getItemContainer()));
			snapshot.setBankSeen(true);
			store.saveBank(snapshot);
		}
		else if (id == InventoryID.INV)
		{
			snapshot.setInventory(toMap(e.getItemContainer()));
		}
		else if (id == InventoryID.WORN)
		{
			snapshot.setEquipment(toMap(e.getItemContainer()));
		}
		else
		{
			return;
		}
		recomputeGp();
		panelDirty = true;
	}

	@Subscribe
	public void onChatMessage(ChatMessage e)
	{
		if (planner == null || (e.getType() != ChatMessageType.GAMEMESSAGE && e.getType() != ChatMessageType.SPAM))
		{
			return;
		}
		String msg = Text.removeTags(e.getMessage());

		ChatParser.KillCount kc = ChatParser.parseKillCount(msg);
		if (kc != null)
		{
			if (snapshot.recordKillCount(kc.getName(), kc.getCount()))
			{
				store.saveCounters(snapshot);
				evaluateAchievements();
				save();
				panelDirty = true;
			}
			return;
		}

		int wave = ChatParser.parseWave(msg);
		if (wave > 0)
		{
			String activity = ActivityNames.waveActivityForRegion(currentRegion());
			if (activity != null)
			{
				onWave(activity, wave, msg.contains("completed"));
			}
			return;
		}

		if (msg.startsWith("Congratulations, you've completed a quest"))
		{
			questsDirty = true;
		}
	}

	private void onWave(String activity, int wave, boolean completed)
	{
		if (snapshot.recordWave(activity, wave))
		{
			store.saveCounters(snapshot);
			evaluateAchievements();
		}
		ActiveSession a = planner.getActive();
		if (a != null && ActivityNames.COLOSSEUM.equals(activity))
		{
			if (!a.isColosseumRunActive())
			{
				a.onColosseumRunStart();
				checkAttemptLimit(a);
			}
			if (completed && wave >= 12)
			{
				a.onColosseumRunEnd();
			}
		}
		save();
		panelDirty = true;
	}

	@Subscribe
	public void onActorDeath(ActorDeath e)
	{
		if (planner == null || e.getActor() != client.getLocalPlayer())
		{
			return;
		}
		ActiveSession a = planner.getActive();
		if (a != null && currentRegion() == ActivityNames.COLOSSEUM_REGION)
		{
			a.onColosseumDeath();
			checkAttemptLimit(a);
			save();
			panelDirty = true;
		}
	}

	private void trackRegion()
	{
		int region = currentRegion();
		if (region != lastRegion)
		{
			ActiveSession a = planner.getActive();
			if (lastRegion == ActivityNames.COLOSSEUM_REGION && a != null && a.isColosseumRunActive())
			{
				a.onColosseumRunEnd(); // left the arena (forfeit / teleport): the next wave starts a new attempt
				save();
			}
			lastRegion = region;
		}
	}

	private void checkAttemptLimit(ActiveSession a)
	{
		BurnoutAdvisor.Limits limits = limits();
		if (BurnoutAdvisor.colosseumLimitReached(a, limits) && !a.isAttemptLimitNotified())
		{
			a.setAttemptLimitNotified(true);
			String msg = "Burnout-Free Planner: " + a.getColosseumAttempts() + " tentativas de Colosseum nesta sessão. Hora de pausar.";
			chat(msg);
			if (config.notifyAttemptLimit())
			{
				notifier.notify(msg);
			}
		}
	}

	private void heartbeat()
	{
		ActiveSession a = planner.getActive();
		if (a == null || a.isPaused())
		{
			return;
		}
		a.setLastSeenMillis(System.currentTimeMillis());
		if (++ticksSinceHeartbeatSave >= HEARTBEAT_SAVE_TICKS)
		{
			ticksSinceHeartbeatSave = 0;
			save();
		}
	}

	private void checkActiveSession()
	{
		ActiveSession a = planner.getActive();
		if (a != null && !a.isPaused() && !a.isOvertimeNotified() && a.isOvertime(System.currentTimeMillis()))
		{
			a.setOvertimeNotified(true);
			String msg = "Burnout-Free Planner: a sessão passou da duração alvo (" + a.getTargetMinutes() + " min).";
			chat(msg);
			if (config.notifyOvertime())
			{
				notifier.notify(msg);
			}
			save();
			panelDirty = true;
		}
	}

	private void readQuests()
	{
		int done = 0;
		Quest[] quests = Quest.values();
		for (Quest q : quests)
		{
			if (q.getState(client) == QuestState.FINISHED)
			{
				done++;
			}
		}
		snapshot.setQuestsCompleted(done);
		snapshot.setQuestsTotal(quests.length);
	}

	private Map<Integer, Long> toMap(ItemContainer container)
	{
		Map<Integer, Long> map = new HashMap<>();
		if (container == null)
		{
			return map;
		}
		for (Item item : container.getItems())
		{
			if (item.getId() < 0 || item.getQuantity() <= 0)
			{
				continue;
			}
			map.merge(itemManager.canonicalize(item.getId()), (long) item.getQuantity(), Long::sum);
		}
		return map;
	}

	private void recomputeGp()
	{
		Map<Integer, Long> fixed = new HashMap<>();
		fixed.put(ItemID.COINS, 1L);
		fixed.put(ItemID.PLATINUM, 1000L);
		snapshot.setGpTotal(GpValuation.total(fixed, itemManager::getItemPrice,
			snapshot.getBank(), snapshot.getInventory(), snapshot.getEquipment()));
	}

	private int currentRegion()
	{
		Player p = client.getLocalPlayer();
		if (p == null)
		{
			return -1;
		}
		return WorldPoint.fromLocalInstance(client, p.getLocalLocation()).getRegionID();
	}

	private void evaluateAchievements()
	{
		if (snapshot.getSkillLevels().isEmpty())
		{
			return; // wait for the first skill read, otherwise the baseline would miss existing 99s
		}
		List<com.osrsgoalplanner.domain.Achievement> fresh = planner.applyAchievements(
			AchievementEngine.evaluate(snapshot, planner.currentStreak(today()), planner.getState().getAchievements()));
		for (com.osrsgoalplanner.domain.Achievement a : fresh)
		{
			chat("Conquista desbloqueada: " + a.getTitle() + " (+" + PlannerService.ACHIEVEMENT_POINTS + " pts)");
		}
		if (!fresh.isEmpty())
		{
			panelDirty = true;
		}
	}

	// ------------------------------------------------------------------ panel actions (called on the EDT)

	@Override
	public void start(int index)
	{
		clientThread.invokeLater(() ->
		{
			if (planner == null)
			{
				return;
			}
			ActionResult r = planner.start(today(), index, System.currentTimeMillis(), new HashMap<>(snapshot.getSkillXp()));
			ActiveSession a = planner.getActive();
			if (r.isOk() && a != null && a.getType() == SessionType.AFK_SKILL)
			{
				String repeated = BurnoutAdvisor.repeatedAfkSkill(planner.getState(), config.afkRepeatLimit());
				if (repeated != null)
				{
					r.message("Você fez " + GoalSeeds.titleCase(repeated) + " nas últimas sessões AFK. Que tal outra skill hoje?");
				}
			}
			afterAction(r);
		});
	}

	@Override
	public void pause()
	{
		clientThread.invokeLater(() ->
		{
			if (planner != null)
			{
				afterAction(planner.pause(System.currentTimeMillis()));
			}
		});
	}

	@Override
	public void resume()
	{
		clientThread.invokeLater(() ->
		{
			if (planner == null)
			{
				return;
			}
			afterAction(client.getGameState() == GameState.LOGGED_IN
				? planner.resume(System.currentTimeMillis())
				: ActionResult.fail("Entre no jogo para retomar a sessão."));
		});
	}

	@Override
	public void complete(int index)
	{
		clientThread.invokeLater(() ->
		{
			if (planner == null)
			{
				return;
			}
			String activity = null;
			ActiveSession a = planner.getActive();
			LocalDate today = today();
			if (a != null && a.getType() == SessionType.AFK_SKILL && today.toString().equals(a.getDate()) && a.getIndex() == index)
			{
				String skill = GpValuation.topXpGain(a.getXpAtStart(), snapshot.getSkillXp());
				activity = skill == null ? null : GoalSeeds.titleCase(skill);
			}
			ActionResult r = planner.complete(today, index, System.currentTimeMillis(), activity);
			evaluateAchievements(); // streak achievements
			afterAction(r);
		});
	}

	@Override
	public void skip(int index, boolean useToken)
	{
		clientThread.invokeLater(() ->
		{
			if (planner != null)
			{
				afterAction(planner.skip(today(), index, useToken));
			}
		});
	}

	@Override
	public List<SwapOption> swapOptions(int index)
	{
		PlannerService p = planner; // PlannerService is thread-safe
		return p == null ? Collections.emptyList() : p.swapOptions(today(), index);
	}

	@Override
	public void swap(int index, SwapOption option)
	{
		clientThread.invokeLater(() ->
		{
			if (planner != null)
			{
				afterAction(planner.swap(today(), index, option.getDate(), option.getIndex()));
			}
		});
	}

	@Override
	public void undoSkip(int index)
	{
		clientThread.invokeLater(() ->
		{
			if (planner != null)
			{
				afterAction(planner.undoSkip(today(), index));
			}
		});
	}

	@Override
	public void changeActivity(int index, PlannedSession replacement)
	{
		clientThread.invokeLater(() ->
		{
			if (planner != null)
			{
				afterAction(planner.changeActivity(today(), index, replacement));
			}
		});
	}

	@Override
	public void claimReward(String name)
	{
		clientThread.invokeLater(() ->
		{
			if (planner == null)
			{
				return;
			}
			for (CustomReward reward : CustomReward.parse(config.customRewards()))
			{
				if (reward.getName().equals(name))
				{
					afterAction(planner.claimReward(reward));
					return;
				}
			}
		});
	}

	@Override
	public void addGoal(GoalType type, String name, String key, long target)
	{
		clientThread.invokeLater(() ->
		{
			if (planner == null)
			{
				return;
			}
			String k = key;
			if (type == GoalType.SKILL_LEVEL)
			{
				k = key.toUpperCase(Locale.ROOT);
				if (!skillNames().contains(k))
				{
					panel.showMessage("Skill desconhecida: " + key + ". Use nomes como ATTACK, SLAYER, SAILING.");
					return;
				}
			}
			else if (type == GoalType.OWN_ITEM && GoalProgressCalculator.parseItemIds(key).isEmpty())
			{
				ItemPrice match = findItem(key);
				if (match == null)
				{
					panel.showMessage("Item não encontrado: " + key + ". Para itens não negociáveis, use o id.");
					return;
				}
				k = String.valueOf(match.getId());
			}
			planner.addGoal(new Goal(type.name().toLowerCase() + "-" + System.currentTimeMillis(), type, name, k, target));
			save();
			refreshPanel();
		});
	}

	@Override
	public void removeGoal(String id)
	{
		clientThread.invokeLater(() ->
		{
			if (planner != null && planner.removeGoal(id))
			{
				save();
				refreshPanel();
			}
		});
	}

	private ItemPrice findItem(String name)
	{
		List<ItemPrice> results = itemManager.search(name);
		for (ItemPrice p : results)
		{
			if (p.getName().equalsIgnoreCase(name.trim()))
			{
				return p;
			}
		}
		return results.isEmpty() ? null : results.get(0);
	}

	private void afterAction(ActionResult r)
	{
		save();
		updateInfoBox();
		refreshPanel();
		if (!r.getMessages().isEmpty())
		{
			String text = String.join("\n", r.getMessages());
			boolean loggedIn = client.getGameState() == GameState.LOGGED_IN;
			if (loggedIn)
			{
				r.getMessages().forEach(m -> chat("Burnout-Free Planner: " + m));
			}
			if (!loggedIn || !r.isOk() || r.getMessages().size() > 1)
			{
				panel.showMessage(text);
			}
		}
	}

	// ------------------------------------------------------------------ rendering

	private void updateInfoBox()
	{
		boolean show = config.showInfobox() && planner != null && planner.getActive() != null;
		if (show && infoBox == null)
		{
			infoBox = new SessionTimerInfoBox(Icons.target(32), this, () -> planner == null ? null : planner.getActive());
			infoBoxManager.addInfoBox(infoBox);
		}
		else if (!show)
		{
			removeInfoBox();
		}
	}

	private void removeInfoBox()
	{
		if (infoBox != null)
		{
			infoBoxManager.removeInfoBox(infoBox);
			infoBox = null;
		}
	}

	private void refreshPanel()
	{
		panelDirty = false;
		ticksSinceRefresh = 0;
		PanelModel model = buildModel();
		SwingUtilities.invokeLater(() -> panel.update(model));
	}

	private PanelModel buildModel()
	{
		if (planner == null)
		{
			return PanelModel.builder().hasProfile(false).build();
		}
		LocalDate today = today();
		long now = System.currentTimeMillis();
		PlannerState state = planner.getState();
		ActiveSession active = planner.getActive();

		List<PanelModel.SessionView> sessions = new ArrayList<>();
		List<PlannedSession> planned = planner.sessionsFor(today);
		for (int i = 0; i < planned.size(); i++)
		{
			PlannedSession s = planned.get(i);
			boolean isActive = active != null && today.toString().equals(active.getDate()) && active.getIndex() == i;
			String counters = null;
			if (isActive && s.getActivity() != null && s.getActivity().toLowerCase(Locale.ROOT).contains("colosseum"))
			{
				counters = "Tentativas de Colosseum: " + active.getColosseumAttempts()
					+ (config.maxColosseumAttempts() > 0 ? "/" + config.maxColosseumAttempts() : "")
					+ " (mortes: " + active.getColosseumDeaths() + ")";
			}
			String detail = (s.getActivity() == null || s.getActivity().isEmpty() ? "" : s.getActivity())
				+ (s.getTargetMinutes() > 0 ? " — alvo " + s.getTargetMinutes() + " min" : "")
				+ " — " + s.getType().getPoints() + " pts";
			sessions.add(new PanelModel.SessionView(i, s.getType().getLabel(), detail,
				statusOf(today, i, isActive), s.getType() == SessionType.REST,
				isActive ? active.getStartedAtMillis() + active.getPausedMillis() : 0, s.getTargetMinutes(), counters,
				planner.canUndoSkip(today, i), isActive && active.isPaused(),
				isActive ? active.elapsedSeconds(now) : 0));
		}

		List<PanelModel.DayView> week = new ArrayList<>();
		LocalDate monday = today.with(DayOfWeek.MONDAY);
		for (int d = 0; d < 7; d++)
		{
			LocalDate date = monday.plusDays(d);
			List<PlannedSession> list = planner.sessionsFor(date);
			StringBuilder sb = new StringBuilder();
			for (int i = 0; i < list.size(); i++)
			{
				if (sb.length() > 0)
				{
					sb.append(" + ");
				}
				sb.append(list.get(i).getType().getLabel());
				PanelModel.Status st = statusOf(date, i, false);
				if (st != PanelModel.Status.PENDING)
				{
					sb.append(" (").append(st.label.toLowerCase(Locale.ROOT)).append(')');
				}
			}
			week.add(new PanelModel.DayView(DayNames.shortName(date.getDayOfWeek()), sb.toString(), date.equals(today)));
		}

		List<GoalProgress> goals = new ArrayList<>();
		for (Goal g : planner.getGoals())
		{
			goals.add(GoalProgressCalculator.progress(g, snapshot));
		}
		goals.sort(Comparator.comparing(GoalProgress::isComplete).thenComparing(GoalProgress::getFraction, Comparator.reverseOrder()));

		List<String> achievements = new ArrayList<>();
		for (String id : state.getAchievements())
		{
			achievements.add(AchievementEngine.titleFor(id));
		}

		List<PanelModel.RewardView> rewards = new ArrayList<>();
		for (CustomReward r : CustomReward.parse(config.customRewards()))
		{
			rewards.add(new PanelModel.RewardView(r.getName(), r.getCost(), r.isUnlocked(state.getPoints()),
				state.getClaimedRewards().contains(r.getName())));
		}

		return PanelModel.builder()
			.hasProfile(true)
			.todayLabel(DayNames.full(today.getDayOfWeek()) + ", " + today)
			.points(state.getPoints())
			.streak(planner.currentStreak(today))
			.skipTokens(state.getSkipTokens())
			.maxSkipTokens(PlannerState.MAX_SKIP_TOKENS)
			.sessions(sessions)
			.warnings(BurnoutAdvisor.warnings(planner, today, now, client.getGameState() == GameState.LOGGED_IN, limits()))
			.week(week)
			.goals(goals)
			.achievements(achievements)
			.rewards(rewards)
			.questsCompleted(snapshot.getQuestsCompleted())
			.questsTotal(snapshot.getQuestsTotal())
			.gpTotal(snapshot.getGpTotal())
			.bankSeen(snapshot.isBankSeen())
			.build();
	}

	private PanelModel.Status statusOf(LocalDate date, int index, boolean active)
	{
		SessionRecord r = planner.recordFor(date, index);
		if (r == null)
		{
			return active ? PanelModel.Status.ACTIVE : PanelModel.Status.PENDING;
		}
		if (r.getOutcome() == SessionRecord.Outcome.COMPLETED)
		{
			return PanelModel.Status.COMPLETED;
		}
		return r.isUsedToken() ? PanelModel.Status.SKIPPED_TOKEN : PanelModel.Status.SKIPPED;
	}

	// ------------------------------------------------------------------ helpers

	private void save()
	{
		if (planner != null)
		{
			store.saveState(planner.getState());
		}
	}

	private void chat(String message)
	{
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}
		chatMessageManager.queue(QueuedMessage.builder()
			.type(ChatMessageType.CONSOLE)
			.runeLiteFormattedMessage(new ChatMessageBuilder().append(message).build())
			.build());
	}

	private WeeklySchedule buildSchedule()
	{
		return WeeklySchedule.fromText(config.monday(), config.tuesday(), config.wednesday(), config.thursday(),
			config.friday(), config.saturday(), config.sunday());
	}

	private BurnoutAdvisor.Limits limits()
	{
		return new BurnoutAdvisor.Limits(config.maxColosseumAttempts(), config.afkRepeatLimit());
	}

	private static LocalDate today()
	{
		return LocalDate.now();
	}

	private static List<Skill> trackedSkills()
	{
		List<Skill> skills = new ArrayList<>();
		for (Skill s : Skill.values())
		{
			if (isTracked(s))
			{
				skills.add(s);
			}
		}
		return skills;
	}

	/**
	 * Skill.OVERALL is deprecated and not a real skill; compare by name to avoid referencing it.
	 */
	private static boolean isTracked(Skill s)
	{
		return !"OVERALL".equals(s.name());
	}

	private static List<String> skillNames()
	{
		List<String> names = new ArrayList<>();
		for (Skill s : trackedSkills())
		{
			names.add(s.name());
		}
		return names;
	}
}
