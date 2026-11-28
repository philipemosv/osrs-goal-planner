package com.osrsgoalplanner;

import com.osrsgoalplanner.domain.WeeklySchedule;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;

@ConfigGroup(GoalPlannerConfig.GROUP)
public interface GoalPlannerConfig extends Config
{
	String GROUP = "osrs-goal-planner";
	String SCHEDULE_HELP = "Formato: TIPO|Atividade|minutos, várias sessões separadas por ';'. "
		+ "Tipos: LEARNING_PVM, MONEY_PVM, AFK_SKILL, MINIGAME, SPEND_GP, REST";

	@ConfigSection(name = "Agenda semanal", description = SCHEDULE_HELP, position = 0)
	String scheduleSection = "schedule";

	@ConfigSection(name = "Anti-burnout", description = "Limites e avisos", position = 1)
	String burnoutSection = "burnout";

	@ConfigSection(name = "Recompensas", description = "Recompensas personalizadas", position = 2)
	String rewardsSection = "rewards";

	@ConfigItem(keyName = "monday", name = "Segunda", description = SCHEDULE_HELP, section = scheduleSection, position = 0)
	default String monday()
	{
		return WeeklySchedule.SEED_MONDAY;
	}

	@ConfigItem(keyName = "tuesday", name = "Terça", description = SCHEDULE_HELP, section = scheduleSection, position = 1)
	default String tuesday()
	{
		return WeeklySchedule.SEED_TUESDAY;
	}

	@ConfigItem(keyName = "wednesday", name = "Quarta", description = SCHEDULE_HELP, section = scheduleSection, position = 2)
	default String wednesday()
	{
		return WeeklySchedule.SEED_WEDNESDAY;
	}

	@ConfigItem(keyName = "thursday", name = "Quinta", description = SCHEDULE_HELP, section = scheduleSection, position = 3)
	default String thursday()
	{
		return WeeklySchedule.SEED_THURSDAY;
	}

	@ConfigItem(keyName = "friday", name = "Sexta", description = SCHEDULE_HELP, section = scheduleSection, position = 4)
	default String friday()
	{
		return WeeklySchedule.SEED_FRIDAY;
	}

	@ConfigItem(keyName = "saturday", name = "Sábado", description = SCHEDULE_HELP, section = scheduleSection, position = 5)
	default String saturday()
	{
		return WeeklySchedule.SEED_SATURDAY;
	}

	@ConfigItem(keyName = "sunday", name = "Domingo", description = SCHEDULE_HELP, section = scheduleSection, position = 6)
	default String sunday()
	{
		return WeeklySchedule.SEED_SUNDAY;
	}

	@Range(min = 0, max = 20)
	@ConfigItem(keyName = "maxColosseumAttempts", name = "Máx. tentativas de Colosseum",
		description = "Tentativas de Colosseum por sessão antes do aviso (0 = sem limite)", section = burnoutSection, position = 0)
	default int maxColosseumAttempts()
	{
		return 3;
	}

	@Range(min = 0, max = 10)
	@ConfigItem(keyName = "afkRepeatLimit", name = "Repetição de skill AFK",
		description = "Sugere trocar quando a mesma skill AFK aparece N sessões seguidas (0 = desligado)", section = burnoutSection, position = 1)
	default int afkRepeatLimit()
	{
		return 3;
	}

	@ConfigItem(keyName = "notifyOvertime", name = "Notificar tempo excedido",
		description = "Notificação quando a sessão passa da duração alvo", section = burnoutSection, position = 2)
	default boolean notifyOvertime()
	{
		return true;
	}

	@ConfigItem(keyName = "notifyAttemptLimit", name = "Notificar limite de tentativas",
		description = "Notificação ao atingir o limite de tentativas de Colosseum", section = burnoutSection, position = 3)
	default boolean notifyAttemptLimit()
	{
		return true;
	}

	@ConfigItem(keyName = "restDayHint", name = "Aviso em dia de descanso",
		description = "Mensagem leve no chat ao logar em dia de REST", section = burnoutSection, position = 4)
	default boolean restDayHint()
	{
		return true;
	}

	@ConfigItem(keyName = "showInfobox", name = "Mostrar timer (infobox)",
		description = "Mostra uma infobox com o tempo da sessão ativa", section = burnoutSection, position = 5)
	default boolean showInfobox()
	{
		return true;
	}

	@ConfigItem(keyName = "customRewards", name = "Recompensas",
		description = "Formato: Nome:pontos;Nome:pontos. Desbloqueiam quando seus pontos chegam ao valor.",
		section = rewardsSection, position = 0)
	default String customRewards()
	{
		return "Comprar um cosmético:100;Noite livre de outro jogo:150;Gastar 10M em algo inútil:300;Fim de semana sem metas:500";
	}
}
