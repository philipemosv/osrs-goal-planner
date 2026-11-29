package com.osrsgoalplanner.ui;

import com.osrsgoalplanner.domain.DayNames;
import com.osrsgoalplanner.domain.GoalProgress;
import com.osrsgoalplanner.domain.GoalType;
import com.osrsgoalplanner.domain.PlannedSession;
import com.osrsgoalplanner.domain.SessionType;
import com.osrsgoalplanner.domain.SwapOption;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;

/**
 * Side panel. Fully rebuilt from a {@link PanelModel}; only the active-session timer label ticks on its own.
 */
public class GoalPlannerPanel extends PluginPanel
{
	private static final Color OK = new Color(0x50C878);
	private static final Color WARN = new Color(0xF0C040);
	private static final Color MUTED = ColorScheme.LIGHT_GRAY_COLOR;

	private final PanelActions actions;
	private final JPanel content = new JPanel();
	private final Timer ticker;
	private final List<Runnable> tickers = new ArrayList<>();
	private PanelModel model;

	public GoalPlannerPanel(PanelActions actions)
	{
		super(true);
		this.actions = actions;
		setLayout(new BorderLayout());
		setBorder(new EmptyBorder(8, 8, 8, 8));
		content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
		add(content, BorderLayout.NORTH);
		ticker = new Timer(1000, e -> tickers.forEach(Runnable::run));
		ticker.start();
		update(PanelModel.builder().hasProfile(false).build());
	}

	public void shutdown()
	{
		ticker.stop();
	}

	/**
	 * Must be called on the EDT.
	 */
	public void update(PanelModel model)
	{
		this.model = model;
		tickers.clear();
		content.removeAll();

		if (!model.isHasProfile())
		{
			content.add(header("Burnout-Free Planner"));
			content.add(muted("Faça login para carregar seu plano."));
			revalidate();
			repaint();
			return;
		}

		content.add(header("Hoje: " + model.getTodayLabel()));
		content.add(stats());
		content.add(gap());

		for (PanelModel.SessionView s : model.getSessions())
		{
			content.add(sessionCard(s));
			content.add(gap());
		}

		if (!model.getWarnings().isEmpty())
		{
			content.add(section("Avisos"));
			for (String w : model.getWarnings())
			{
				content.add(wrapped(w, WARN));
			}
			content.add(gap());
		}

		content.add(section("Semana"));
		for (PanelModel.DayView d : model.getWeek())
		{
			JLabel l = wrapped("<b>" + d.getDay() + "</b> " + d.getText(), d.isToday() ? Color.WHITE : MUTED);
			content.add(l);
		}
		content.add(gap());

		content.add(goalsHeader());
		for (GoalProgress g : model.getGoals())
		{
			content.add(goalRow(g));
		}
		content.add(gap());

		content.add(section("Conquistas (" + model.getAchievements().size() + ")"));
		if (model.getAchievements().isEmpty())
		{
			content.add(muted("Nenhuma ainda."));
		}
		for (String a : model.getAchievements())
		{
			content.add(wrapped("★ " + a, OK));
		}
		content.add(gap());

		content.add(section("Recompensas"));
		if (model.getRewards().isEmpty())
		{
			content.add(muted("Configure em Recompensas nas opções do plugin."));
		}
		for (PanelModel.RewardView r : model.getRewards())
		{
			content.add(rewardRow(r));
		}
		content.add(gap());

		content.add(section("Dados"));
		content.add(muted("Quests: " + model.getQuestsCompleted() + "/" + model.getQuestsTotal()));
		String gp = NumberFormat.getIntegerInstance(Locale.ROOT).format(model.getGpTotal()) + " gp";
		content.add(muted("Patrimônio: " + gp + (model.isBankSeen() ? "" : " (abra o banco para incluir)")));

		revalidate();
		repaint();
	}

	// ------------------------------------------------------------------ sections

	private JPanel stats()
	{
		JPanel p = new JPanel(new GridLayout(1, 3, 4, 0));
		p.setAlignmentX(Component.LEFT_ALIGNMENT);
		p.add(stat("Pontos", String.valueOf(model.getPoints())));
		p.add(stat("Streak", model.getStreak() + "d"));
		p.add(stat("Vales", model.getSkipTokens() + "/" + model.getMaxSkipTokens()));
		return p;
	}

	private JPanel stat(String label, String value)
	{
		JPanel p = new JPanel(new BorderLayout());
		p.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		p.setBorder(new EmptyBorder(4, 4, 4, 4));
		JLabel v = new JLabel(value, JLabel.CENTER);
		v.setFont(FontManager.getRunescapeBoldFont());
		v.setForeground(Color.WHITE);
		JLabel l = new JLabel(label, JLabel.CENTER);
		l.setFont(FontManager.getRunescapeSmallFont());
		l.setForeground(MUTED);
		p.add(v, BorderLayout.CENTER);
		p.add(l, BorderLayout.SOUTH);
		return p;
	}

	private JPanel sessionCard(PanelModel.SessionView s)
	{
		JPanel card = new JPanel();
		card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
		card.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		card.setBorder(new EmptyBorder(6, 6, 6, 6));
		card.setAlignmentX(Component.LEFT_ALIGNMENT);

		JLabel title = new JLabel(s.getTitle());
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(Color.WHITE);
		card.add(title);
		card.add(wrapped(s.getDetail(), MUTED));

		JLabel status = new JLabel();
		status.setFont(FontManager.getRunescapeSmallFont());
		if (s.getStatus() == PanelModel.Status.ACTIVE)
		{
			Runnable tick = () -> status.setText(activeText(s));
			tick.run();
			tickers.add(tick);
		}
		else
		{
			status.setText(s.getStatus().label);
			status.setForeground(s.getStatus() == PanelModel.Status.COMPLETED ? OK : MUTED);
		}
		card.add(status);
		if (s.getCounters() != null)
		{
			card.add(wrapped(s.getCounters(), MUTED));
		}

		boolean open = s.getStatus() == PanelModel.Status.PENDING || s.getStatus() == PanelModel.Status.ACTIVE;
		if (open)
		{
			JPanel buttons = new JPanel(new GridLayout(2, 2, 3, 3));
			buttons.setOpaque(false);
			buttons.setAlignmentX(Component.LEFT_ALIGNMENT);
			if (s.getStatus() == PanelModel.Status.PENDING)
			{
				buttons.add(button("Iniciar", () -> actions.start(s.getIndex())));
			}
			else if (s.isPaused())
			{
				buttons.add(button("Retomar", actions::resume));
			}
			else
			{
				buttons.add(button("Pausar", actions::pause));
			}
			buttons.add(button("Concluir", () -> actions.complete(s.getIndex())));
			buttons.add(button("Pular", () -> onSkip(s)));
			buttons.add(button("Trocar", () -> onSwap(s)));
			card.add(Box.createVerticalStrut(4));
			card.add(buttons);
			card.add(Box.createVerticalStrut(3));
			card.add(wide(button("Outra atividade", () -> onChangeActivity(s))));
		}
		else if (s.isUndoable())
		{
			card.add(Box.createVerticalStrut(4));
			card.add(wide(button("Desfazer pulo", () -> actions.undoSkip(s.getIndex()))));
		}
		return card;
	}

	private static JPanel wide(JButton button)
	{
		JPanel p = new JPanel(new GridLayout(1, 1));
		p.setOpaque(false);
		p.setAlignmentX(Component.LEFT_ALIGNMENT);
		p.add(button);
		return p;
	}

	private String activeText(PanelModel.SessionView s)
	{
		long secs = s.isPaused() ? s.getElapsedSeconds()
			: Math.max(0, (System.currentTimeMillis() - s.getStartedAtMillis()) / 1000);
		String elapsed = String.format("%d:%02d:%02d", secs / 3600, (secs % 3600) / 60, secs % 60);
		boolean over = s.getTargetMinutes() > 0 && secs > s.getTargetMinutes() * 60L;
		return "<html><font color='" + (over ? "#ff6060" : s.isPaused() ? "#f0c040" : "#50c878") + "'>"
			+ (s.isPaused() ? "Pausada " : "Em andamento ") + elapsed
			+ (s.getTargetMinutes() > 0 ? " / " + s.getTargetMinutes() + " min" : "") + "</font></html>";
	}

	private JPanel goalsHeader()
	{
		JPanel p = new JPanel(new BorderLayout());
		p.setAlignmentX(Component.LEFT_ALIGNMENT);
		p.add(section("Objetivos"), BorderLayout.WEST);
		JButton add = button("+", this::onAddGoal);
		add.setToolTipText("Adicionar objetivo");
		p.add(add, BorderLayout.EAST);
		p.setMaximumSize(new Dimension(Integer.MAX_VALUE, p.getPreferredSize().height));
		return p;
	}

	private JPanel goalRow(GoalProgress g)
	{
		JPanel row = new JPanel(new BorderLayout(4, 0));
		row.setAlignmentX(Component.LEFT_ALIGNMENT);
		row.setBorder(new EmptyBorder(2, 0, 2, 0));

		JProgressBar bar = new JProgressBar(0, 1000);
		bar.setValue((int) Math.round(g.getFraction() * 1000));
		bar.setStringPainted(true);
		bar.setString(g.getGoal().getName() + "  " + format(g));
		bar.setForeground(g.isComplete() ? OK : ColorScheme.BRAND_ORANGE);
		bar.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		bar.setFont(FontManager.getRunescapeSmallFont());
		bar.setToolTipText(g.getGoal().getType().getLabel() + " — " + g.getGoal().getName());
		row.add(bar, BorderLayout.CENTER);

		JButton remove = button("x", () -> {
			int ok = JOptionPane.showConfirmDialog(this, "Remover objetivo \"" + g.getGoal().getName() + "\"?",
				"Burnout-Free Planner", JOptionPane.YES_NO_OPTION);
			if (ok == JOptionPane.YES_OPTION)
			{
				actions.removeGoal(g.getGoal().getId());
			}
		});
		remove.setToolTipText("Remover");
		remove.setPreferredSize(new Dimension(22, 18));
		row.add(remove, BorderLayout.EAST);
		row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
		return row;
	}

	private static String format(GoalProgress g)
	{
		if (g.getGoal().getType() == GoalType.GP_TOTAL)
		{
			return shortGp(g.getCurrent()) + "/" + shortGp(g.getTarget());
		}
		return g.getCurrent() + "/" + g.getTarget();
	}

	private static String shortGp(long v)
	{
		if (v >= 1_000_000_000L)
		{
			return String.format(Locale.ROOT, "%.1fB", v / 1e9);
		}
		if (v >= 1_000_000L)
		{
			return String.format(Locale.ROOT, "%.1fM", v / 1e6);
		}
		if (v >= 1_000L)
		{
			return String.format(Locale.ROOT, "%.0fK", v / 1e3);
		}
		return String.valueOf(v);
	}

	private JPanel rewardRow(PanelModel.RewardView r)
	{
		JPanel row = new JPanel(new BorderLayout(4, 0));
		row.setAlignmentX(Component.LEFT_ALIGNMENT);
		Color color = r.isClaimed() ? MUTED : r.isUnlocked() ? OK : Color.WHITE;
		row.add(wrapped(r.getName() + " (" + r.getCost() + ")", color), BorderLayout.CENTER);
		JButton claim = button(r.isClaimed() ? "Feito" : "Resgatar", () -> actions.claimReward(r.getName()));
		claim.setEnabled(r.isUnlocked() && !r.isClaimed());
		row.add(claim, BorderLayout.EAST);
		row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
		return row;
	}

	// ------------------------------------------------------------------ dialogs

	private void onSkip(PanelModel.SessionView s)
	{
		boolean useToken = false;
		if (model.getSkipTokens() > 0 && !s.isRest())
		{
			int answer = JOptionPane.showConfirmDialog(this,
				"Usar um vale de pulo? (" + model.getSkipTokens() + " disponíveis)\nCom vale, o streak não quebra.",
				"Pular sessão", JOptionPane.YES_NO_CANCEL_OPTION);
			if (answer == JOptionPane.CANCEL_OPTION || answer == JOptionPane.CLOSED_OPTION)
			{
				return;
			}
			useToken = answer == JOptionPane.YES_OPTION;
		}
		actions.skip(s.getIndex(), useToken);
	}

	private void onChangeActivity(PanelModel.SessionView s)
	{
		List<SessionType> types = new ArrayList<>();
		JComboBox<String> type = new JComboBox<>();
		for (SessionType t : SessionType.values())
		{
			if (t != SessionType.REST)
			{
				types.add(t);
				type.addItem(t.getLabel() + " (" + t.getPoints() + " pts)");
			}
		}
		JTextField activity = new JTextField();
		JSpinner minutes = new JSpinner(new SpinnerNumberModel(Math.min(s.getTargetMinutes() > 0 ? s.getTargetMinutes() : 60, 600), 0, 600, 15));
		Object[] form = {"Tipo", type, "Atividade (opcional)", activity, "Minutos (0 = sem alvo)", minutes,
			"Vale só para hoje."};
		int answer = JOptionPane.showConfirmDialog(this, form, "Outra atividade", JOptionPane.OK_CANCEL_OPTION,
			JOptionPane.PLAIN_MESSAGE);
		if (answer == JOptionPane.OK_OPTION)
		{
			actions.changeActivity(s.getIndex(), new PlannedSession(types.get(type.getSelectedIndex()),
				activity.getText().trim(), (Integer) minutes.getValue()));
		}
	}

	private void onSwap(PanelModel.SessionView s)
	{
		List<SwapOption> options = actions.swapOptions(s.getIndex());
		if (options.isEmpty())
		{
			JOptionPane.showMessageDialog(this, "Não há sessões pendentes mais tarde nesta semana para trocar.");
			return;
		}
		String[] labels = new String[options.size()];
		for (int i = 0; i < options.size(); i++)
		{
			SwapOption o = options.get(i);
			labels[i] = DayNames.shortName(o.getDate().getDayOfWeek()) + " — " + o.getSession().describe();
		}
		Object choice = JOptionPane.showInputDialog(this, "Trocar \"" + s.getTitle() + "\" com:", "Trocar sessão",
			JOptionPane.PLAIN_MESSAGE, null, labels, labels[0]);
		if (choice == null)
		{
			return;
		}
		for (int i = 0; i < labels.length; i++)
		{
			if (labels[i].equals(choice))
			{
				actions.swap(s.getIndex(), options.get(i));
				return;
			}
		}
	}

	private void onAddGoal()
	{
		JComboBox<GoalType> type = new JComboBox<>(GoalType.values());
		JTextField name = new JTextField();
		JTextField key = new JTextField();
		JTextField target = new JTextField();
		JPanel form = new JPanel(new GridLayout(0, 1, 2, 2));
		form.add(new JLabel("Tipo"));
		form.add(type);
		form.add(new JLabel("Nome exibido"));
		form.add(name);
		form.add(new JLabel("<html>Chave: skill (ATTACK), item (nome ou ids<br>separados por vírgula), boss ou atividade</html>"));
		form.add(key);
		form.add(new JLabel("Alvo (nível, quantidade, KC, wave, GP)"));
		form.add(target);

		int ok = JOptionPane.showConfirmDialog(this, form, "Novo objetivo", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
		if (ok != JOptionPane.OK_OPTION)
		{
			return;
		}
		long t;
		try
		{
			t = Long.parseLong(target.getText().trim().replace(".", "").replace(",", ""));
		}
		catch (NumberFormatException e)
		{
			JOptionPane.showMessageDialog(this, "Alvo inválido.");
			return;
		}
		GoalType gt = (GoalType) type.getSelectedItem();
		String k = key.getText().trim();
		String n = name.getText().trim().isEmpty() ? gt.getLabel() + ": " + k : name.getText().trim();
		if (gt != GoalType.GP_TOTAL && k.isEmpty())
		{
			JOptionPane.showMessageDialog(this, "Informe a chave do objetivo.");
			return;
		}
		actions.addGoal(gt, n, k, t);
	}

	public void showMessage(String message)
	{
		SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, message, "Burnout-Free Planner", JOptionPane.INFORMATION_MESSAGE));
	}

	// ------------------------------------------------------------------ widgets

	private static JLabel header(String text)
	{
		JLabel l = new JLabel(text);
		l.setFont(FontManager.getRunescapeBoldFont());
		l.setForeground(ColorScheme.BRAND_ORANGE);
		l.setBorder(new EmptyBorder(0, 0, 6, 0));
		l.setAlignmentX(Component.LEFT_ALIGNMENT);
		return l;
	}

	private static JLabel section(String text)
	{
		JLabel l = new JLabel(text);
		l.setFont(FontManager.getRunescapeBoldFont());
		l.setForeground(Color.WHITE);
		l.setBorder(BorderFactory.createEmptyBorder(4, 0, 2, 0));
		l.setAlignmentX(Component.LEFT_ALIGNMENT);
		return l;
	}

	private static JLabel muted(String text)
	{
		return wrapped(text, MUTED);
	}

	private static JLabel wrapped(String text, Color color)
	{
		JLabel l = new JLabel("<html><body style='width:" + (PANEL_WIDTH - 40) + "px'>" + text + "</body></html>");
		l.setFont(FontManager.getRunescapeSmallFont());
		l.setForeground(color);
		l.setAlignmentX(Component.LEFT_ALIGNMENT);
		return l;
	}

	private static Component gap()
	{
		return Box.createVerticalStrut(6);
	}

	private static JButton button(String text, Runnable onClick)
	{
		JButton b = new JButton(text);
		b.setFont(FontManager.getRunescapeSmallFont());
		b.setFocusPainted(false);
		b.addActionListener(e -> onClick.run());
		return b;
	}
}
