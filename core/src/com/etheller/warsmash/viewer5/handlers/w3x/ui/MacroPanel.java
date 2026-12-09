package com.etheller.warsmash.viewer5.handlers.w3x.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.TimeUtils;
import com.etheller.warsmash.parsers.fdf.frames.AbstractRenderableFrame;
import com.etheller.warsmash.util.SessionResources;
import com.etheller.warsmash.util.War3ID;
import com.etheller.warsmash.viewer5.handlers.w3x.rendersim.ability.AbilityDataUI;
import com.etheller.warsmash.viewer5.handlers.w3x.rendersim.ability.IconUI;
import com.etheller.warsmash.viewer5.handlers.w3x.simulation.macro.MacroPlanExecutor;
import com.etheller.warsmash.viewer5.handlers.w3x.simulation.macro.MacroStatusLine;
import com.etheller.warsmash.viewer5.handlers.w3x.simulation.macro.MacroTicket;
import com.etheller.warsmash.viewer5.handlers.w3x.simulation.macro.MacroTicketKind;
import com.etheller.warsmash.viewer5.handlers.w3x.simulation.macro.Stuck;
import com.etheller.warsmash.viewer5.handlers.w3x.simulation.macro.TicketState;
import com.etheller.warsmash.viewer5.handlers.w3x.simulation.players.CPlayer;

/**
 * The macro panel: two small round buttons above the skill arc, and the sheet each one opens.
 * <p>
 * The sheet is nearly the whole screen, because the point of it is to see the plan at once, and because the player opens
 * it to do one small thing and closes it again. The price is that it covers the world and the tray while it is open; the
 * resource bar stays readable at the top, since a plan is about food and gold.
 * <p>
 * The settled design is {@code docs/mockups/macro-redesign.html}, variant A, drawn over a real mission screenshot. Its
 * body is two columns: the plan down the left as one queue -- number, icon, name, and what the ticket is waiting for --
 * and the icons of the open tab to its right, buildings and researches under their own headings, or one flat list of
 * what the halls train. The queue is the same on both tabs, because a tab is a place to add, not a second plan, and a
 * ticket keeps the number it has whichever sheet is open. {@link MacroLayout.Sheet} holds every number of that layout in
 * dp, so the drawing, the hit test and the test that holds the sheet against the sketch all read one set of numbers,
 * and the same set is written out as a picture by {@code MacroSheetTest}.
 * <p>
 * The two round buttons carry the design's art: the icon of the first thing on the sheet they open, with the count of
 * waiting tickets as a badge on the ring's shoulder, rather than a number with a word under it.
 * <p>
 * Four deliberate departures from the sketch, each for a reason the sketch could not have: the queue pages with two
 * arrows instead of scrolling, because on a touch screen a scroll has to swallow drags and drags belong to the stick and
 * to aiming; a locked icon still adds its ticket, as issue #28 settled, because planning a locked building and watching
 * it wait for its requirement is the point of a plan; the footer's gold-and-lumber total is not drawn yet, because a
 * ticket's price is the ability's at the moment it is bought and a total recomputed here could disagree with the gold
 * actually charged; and the sketch's upgrade-level chips are missing for the same reason.
 * <p>
 * The panel decides nothing. Everything it shows comes from {@link MacroPlanExecutor}, and every edit goes through its
 * own add/sooner/later/remove, which is the seam a future multiplayer command would call. The numbers are dp measured
 * from the screen's bottom-left corner, and every one of them goes through {@link #sx} or {@link #sy} -- the interface's
 * x 0 is not the screen's left edge, so a panel that drew in one space and hit-tested in another would answer taps a
 * hand's width away from where it painted.
 */
final class MacroPanel {
	/** Which sheet is open. Only one at a time: the two are two views of one numbering, not two places to be. */
	enum Sheet {
		NONE, BUILD, ARMY
	}

	// The two buttons, stacked up the right edge a clear gap above the hero tray. The height is not tuned by eye: it
	// comes from the tray's own topmost point (its ultimate's learn badge), so the pair cannot end up drawn over the
	// skill arc again when the tray's numbers change.
	private static final float BUTTON_RADIUS = 18f;
	private static final float BUTTON_INSET = 14f;
	private static final float ARMY_CENTRE = MacroLayout.buttonCentreDp(0, HeroTray.clusterTopDp(), BUTTON_RADIUS);
	private static final float BUILD_CENTRE = MacroLayout.buttonCentreDp(1, HeroTray.clusterTopDp(), BUTTON_RADIUS);
	// The sheet's geometry is the sketch's, and it lives in one place: MacroLayout.Sheet. These names are aliases,
	// not copies, so the drawing, the hit test, and the test that holds the sheet against the sketch all read the
	// same numbers.
	private static final float LABEL = MacroLayout.Sheet.LABEL;
	private static final float TALLY = MacroLayout.Sheet.TALLY;
	private static final float SECTION_GAP = MacroLayout.Sheet.SECTION_GAP;
	private static final float INFO = MacroLayout.Sheet.INFO;
	private static final float TAB_WIDTH = MacroLayout.Sheet.TAB_WIDTH;
	private static final float CHIP_HEIGHT = MacroLayout.Sheet.CHIP_HEIGHT;
	private static final float CHIP_TEXT = MacroLayout.Sheet.CHIP_TEXT;
	private static final float HEADER_GAP = MacroLayout.Sheet.HEADER_GAP;
	private static final float PAUSE_CHIP = MacroLayout.Sheet.PAUSE_CHIP;
	private static final float FOOD_BAR = MacroLayout.Sheet.FOOD_BAR;
	private static final float FOOD_BAR_HEIGHT = MacroLayout.Sheet.FOOD_BAR_HEIGHT;
	private static final float FOOD_TEXT = MacroLayout.Sheet.FOOD_TEXT;
	private static final float ROW_ICON = MacroLayout.Sheet.ROW_ICON;
	private static final float ROW_NUMBER = MacroLayout.Sheet.ROW_NUMBER;
	private static final float ROW_TEXT = MacroLayout.Sheet.ROW_TEXT;
	private static final float ROW_REMOVE = MacroLayout.Sheet.ROW_REMOVE;
	private static final float ROW_EDGE = MacroLayout.Sheet.ROW_EDGE;
	/** How often the grid is rebuilt from the engine: the icon states are the ability gate's, not a frame's. */
	private static final long REFRESH_MS = 400L;

	private static final Color PANEL_COLOR = new Color(0.075f, 0.058f, 0.030f, 0.96f);
	private static final Color HEADER_COLOR = new Color(0.125f, 0.100f, 0.058f, 0.98f);
	private static final Color CELL_COLOR = new Color(0.105f, 0.082f, 0.040f, 1f);
	/** A queue row's strip: darker than a cell, because the row's colour is the 2dp edge down its left, not its frame. */
	private static final Color ROW_COLOR = new Color(0.106f, 0.082f, 0.051f, 1f);
	private static final Color GOLD = new Color(0.784f, 0.647f, 0.322f, 1f);
	private static final Color GOLD_DIM = new Color(0.54f, 0.443f, 0.212f, 1f);
	private static final Color AMBER = new Color(0.66f, 0.46f, 0.16f, 1f);
	private static final Color TEXT = new Color(0.91f, 0.863f, 0.722f, 1f);
	private static final Color SUB = new Color(0.60f, 0.545f, 0.384f, 1f);
	private static final Color DANGER = new Color(0.69f, 0.337f, 0.247f, 1f);
	private static final Color CHIP = new Color(0.16f, 0.13f, 0.075f, 1f);
	private static final Color LOCKED_TINT = new Color(0.34f, 0.34f, 0.34f, 0.55f);
	private static final Color BADGE_PULSE = new Color(1f, 0.84f, 0.42f, 1f);
	private static final String LOG_TAG = "MACRO";

	private final MeleeUI ui;
	private final GlyphLayout layout = new GlyphLayout();
	private Sheet sheet = Sheet.NONE;
	private float unit;
	private float left;
	private float right;
	private float bottom;
	private MacroPlanExecutor lastExecutor;
	private long geometryLoggedMs;

	/** The cells as last built, so that a tap hits what the frame drew. Rebuilt on a beat, not on every frame. */
	private List<Cell> cells;
	/** The queue's rows, and the blocks the grid drew, built with the cells and for the same beat. */
	private List<Cell> queueRows;
	private List<Section> sections;
	private long rebuildAtMs;
	/** How far the grid is scrolled, and which row the queue starts on: two areas, two pagers. */
	private float scrollDp;
	private int queueFirstRow;
	private float gridContentDp;
	/** A drag on the sheet: which column took it, how far the finger has travelled, and how much of that is spent. */
	private boolean scrolling;
	private boolean scrollQueue;
	private float scrollLastYDp;
	private float scrollAccDp;
	private float scrollTravelDp;
	private long scrollRebuildAtMs;
	/** The whole plan, not the page of it on screen: the tally and the summary speak for all of it. */
	private int queueCount;
	private final int[] queueCounts = new int[3];
	private String foodText = "";
	private float foodFraction;
	/** What the last tap was about, in words, under the grid: the name a cell does not print. */
	private String info = "";

	/** The two buttons' art, cached: the icons of the sheets' first entries, which do not change between closes. */
	private Texture artBuild;
	private Texture artArmy;
	private HeroTrayIcons icons;
	private long artRetryAtMs;
	/** The font whose digits were last measured, and their fixed advance. */
	private BitmapFont digitFont;
	private float digitWidth;
	/** One glyph laid out per character, per font: a string drawn a character at a time is otherwise 200 layouts a frame. */
	private final Map<BitmapFont, Map<Character, GlyphLayout>> glyphs = new HashMap<>();
	private BitmapFont captionFont;
	private int captionPx;
	private BitmapFont titleFont;
	private int titlePx;
	private BitmapFont chipFont;
	private int chipPx;

	/**
	 * One thing the sheet draws that a finger can hit: a ticket's row in the queue, or an icon in the grid. The two
	 * share a shape because they share a hit test -- a rectangle, what it is, and what a tap on it does -- and keeping
	 * them one type is what stops the drawn and the tappable from drifting apart.
	 */
	private static final class Cell {
		float leftDp;
		float bottomDp;
		float widthDp;
		float heightDp;
		War3ID rawcode;
		/** A queue row rather than a grid icon: rows carry a name and a state, and the grid carries an owned count. */
		boolean row;
		/** The plan index a tap edits, which is not the number the row prints: people count from one. */
		int index = -1;
		int number = -1;
		MacroTicketKind kind = MacroTicketKind.BUILD;
		int owned;
		String name = "";
		boolean locked;
		boolean ready;
		boolean waiting;
		boolean pending;
		boolean stuck;
		/** A ticket's state, or a locked icon's reason, in the words the row has room for. */
		String status = "";

		float rightDp() {
			return this.leftDp + this.widthDp;
		}

		float topDp() {
			return this.bottomDp + this.heightDp;
		}

		float iconLeftDp() {
			return this.leftDp + ROW_NUMBER + 4f;
		}

		float textLeftDp() {
			return iconLeftDp() + ROW_ICON + ROW_TEXT;
		}

		float removeLeftDp() {
			return rightDp() - ROW_REMOVE;
		}

		float numberRightDp() {
			return this.leftDp + ROW_NUMBER;
		}

		boolean inside(final float xDp, final float yDp) {
			return (xDp >= this.leftDp) && (xDp <= rightDp()) && (yDp >= this.bottomDp) && (yDp <= topDp());
		}

		/** The x at a row's right end, hit generously: it removes a ticket, and a near miss would move it instead. */
		boolean onRemove(final float xDp, final float yDp) {
			return inside(xDp, yDp) && (xDp >= removeLeftDp());
		}
	}

	/** A labelled block of icons on the right of the sheet: buildings, researches, or a race's units. */
	private static final class Block {
		final String label;
		final List<War3ID> rawcodes;

		Block(final String label, final List<War3ID> rawcodes) {
			this.label = label;
			this.rawcodes = rawcodes;
		}
	}

	/** Where a block's label was drawn this beat, so the label and the icons under it cannot come apart. */
	private static final class Section {
		final String label;
		float labelTopDp;

		Section(final String label) {
			this.label = label;
		}
	}

	MacroPanel(final MeleeUI ui) {
		this.ui = ui;
	}

	// ------------------------------------------------------------------ geometry

	/** Where the interface is on this screen, in UI world units: the same corner the tray is laid out from. */
	private void layoutInterface() {
		final float density = (Gdx.graphics == null) ? 1f : Math.max(1f, Gdx.graphics.getDensity());
		MeleeUI.screenCoordsVector.set(0f, 0f);
		final float x0 = this.ui.uiViewport.unproject(MeleeUI.screenCoordsVector).x;
		MeleeUI.screenCoordsVector.set(100f, 0f);
		final float x100 = this.ui.uiViewport.unproject(MeleeUI.screenCoordsVector).x;
		this.unit = ((x100 - x0) / 100f) * density;
		this.left = this.ui.minimapPanel.heroInterfaceLeft();
		this.right = this.left + this.ui.uiViewport.getWorldWidth();
		this.bottom = this.ui.minimapPanel.heroInterfaceTop() - this.ui.uiViewport.getWorldHeight();
	}

	/** A dp length, in world units. */
	private float dp(final float value) {
		return value * this.unit;
	}

	/**
	 * A dp position on the screen, in world units. The interface's x 0 is not the screen's left edge -- the viewport is
	 * wider than the 4:3 interface and sticks out on both sides of it -- so drawing and hit-testing both go through this
	 * pair and neither can drift from the other.
	 */
	private float sx(final float xDp) {
		return this.left + (xDp * this.unit);
	}

	private float sy(final float yDp) {
		return this.bottom + (yDp * this.unit);
	}

	private float xDp(final float worldX) {
		return (worldX - this.left) / this.unit;
	}

	private float yDp(final float worldY) {
		return (worldY - this.bottom) / this.unit;
	}

	private float screenWidthDp() {
		return this.ui.uiViewport.getWorldWidth() / this.unit;
	}

	private float screenHeightDp() {
		return this.ui.uiViewport.getWorldHeight() / this.unit;
	}

	private MacroLayout.Sheet geometry() {
		return MacroLayout.Sheet.of(screenWidthDp(), screenHeightDp());
	}

	private float panelLeftDp() {
		return geometry().panelLeft();
	}

	private float panelRightDp() {
		return geometry().panelRight();
	}

	private float panelBottomDp() {
		return geometry().panelBottom();
	}

	private float panelTopDp() {
		return geometry().panelTop();
	}

	private float headerBottomDp() {
		return geometry().headerBottom();
	}

	private float bodyTopDp() {
		return geometry().bodyTop();
	}

	private float bodyBottomDp() {
		return geometry().bodyBottom();
	}

	private float bodyLeftDp() {
		return geometry().bodyLeft();
	}

	private float bodyRightDp() {
		return geometry().bodyRight();
	}

	private float queueRightDp() {
		return geometry().queueRight();
	}

	private float gridLeftDp() {
		return geometry().gridLeft();
	}

	private float gridWidthDp() {
		return geometry().gridWidth();
	}

	private float bodyHeightDp() {
		return bodyTopDp() - bodyBottomDp();
	}

	private int columns() {
		return geometry().columns();
	}

	private float queueRowsTopDp() {
		return geometry().rowsTop();
	}

	private float queueTallyTopDp() {
		return geometry().tallyTop();
	}

	private float queueRowsBottomDp() {
		return geometry().rowsBottom();
	}

	private int queueRowsFit() {
		return geometry().rowsFit();
	}

	// The two round buttons, laid out from the screen's right edge, above the arc.
	private float buttonCentreX() {
		return screenWidthDp() - BUTTON_INSET - BUTTON_RADIUS;
	}

	private float buttonCentreY(final Sheet which) {
		return (which == Sheet.BUILD) ? BUILD_CENTRE : ARMY_CENTRE;
	}

	private boolean insideButton(final float xDp, final float yDp, final Sheet which) {
		final float dx = xDp - buttonCentreX();
		final float dy = yDp - buttonCentreY(which);
		return ((dx * dx) + (dy * dy)) <= (BUTTON_RADIUS * BUTTON_RADIUS);
	}

	private boolean insidePanel(final float xDp, final float yDp) {
		return (xDp >= panelLeftDp()) && (xDp <= panelRightDp()) && (yDp >= panelBottomDp())
				&& (yDp <= panelTopDp());
	}

	// The header, left to right: two tabs, then the supply line right-aligned, then the way out.
	private float tabLeftDp(final Sheet which) {
		return (which == Sheet.BUILD) ? geometry().tabLeftBuild() : geometry().tabLeftUnits();
	}

	private float tabBottomDp() {
		return geometry().tabBottom();
	}

	private float tabHeightDp() {
		return CHIP_HEIGHT;
	}

	private boolean insideTab(final float xDp, final float yDp, final Sheet which) {
		return (xDp >= tabLeftDp(which)) && (xDp <= (tabLeftDp(which) + TAB_WIDTH)) && (yDp >= tabBottomDp())
				&& (yDp <= (tabBottomDp() + tabHeightDp()));
	}

	private float closeLeftDp() {
		return geometry().closeLeft();
	}

	private boolean insideClose(final float xDp, final float yDp) {
		return (xDp >= closeLeftDp()) && (xDp <= (closeLeftDp() + CHIP_HEIGHT)) && (yDp >= tabBottomDp())
				&& (yDp <= (tabBottomDp() + CHIP_HEIGHT));
	}

	private float pauseLeftDp() {
		return geometry().pauseLeft();
	}

	private boolean insidePause(final float xDp, final float yDp) {
		return (xDp >= pauseLeftDp()) && (xDp <= (pauseLeftDp() + PAUSE_CHIP)) && (yDp >= tabBottomDp())
				&& (yDp <= (tabBottomDp() + CHIP_HEIGHT));
	}

	private float foodBarLeftDp() {
		return geometry().barLeft();
	}

	private float foodTextRightDp() {
		return geometry().foodTextRight();
	}

	private boolean insideQueueArrow(final float xDp, final float yDp, final boolean down) {
		return insidePager(xDp, yDp, down, true);
	}

	private boolean insideArrow(final float xDp, final float yDp, final boolean down) {
		return insidePager(xDp, yDp, down, false);
	}

	/** One pager chip, hit as the rect it is drawn as: a list that cannot be reached is worse than a long list. */
	private boolean insidePager(final float xDp, final float yDp, final boolean down, final boolean queue) {
		if (queue ? !queueOverflows() : !gridOverflows()) {
			return false;
		}
		final MacroLayout.Sheet sheet = geometry();
		final float left = queue ? sheet.queuePagerLeft(down) : sheet.gridPagerLeft(down);
		final float bottom = queue ? sheet.queuePagerBottom() : sheet.gridPagerBottom();
		return (xDp >= left) && (xDp <= (left + MacroLayout.PAGER)) && (yDp >= bottom)
				&& (yDp <= (bottom + MacroLayout.PAGER));
	}

	private boolean queueOverflows() {
		return (this.queueRows != null) && (this.queueRows.size() > queueRowsFit());
	}

	private boolean gridOverflows() {
		return this.gridContentDp > bodyHeightDp();
	}
	// ------------------------------------------------------------------ the cells

	/**
	 * Everything the sheet shows this beat: the queue down the left, and the icons of the open tab to its right.
	 * <p>
	 * The queue is one list on both tabs. A tab is a place to add, not a second plan, so a ticket keeps the number it
	 * has whichever sheet is open -- the build sheet's 3 and the units sheet's 3 are the same 3, and one tap moves it
	 * for both.
	 */
	/** The queue as drawn this beat: never null, so drawing before the first rebuild is an empty column, not a crash. */
	private List<Cell> queue() {
		return (this.queueRows == null) ? Collections.<Cell>emptyList() : this.queueRows;
	}

	private List<Section> sections() {
		return (this.sections == null) ? Collections.<Section>emptyList() : this.sections;
	}

	private List<Cell> cells(final MacroPlanExecutor executor) {
		if ((this.cells != null) && (TimeUtils.millis() < this.rebuildAtMs)) {
			return this.cells;
		}
		this.rebuildAtMs = TimeUtils.millis() + REFRESH_MS;
		final List<Cell> built = new ArrayList<>();
		final List<Cell> queue = new ArrayList<>();
		final List<Section> rebuilt = new ArrayList<>();
		this.gridContentDp = 0f;
		this.foodText = "";
		this.foodFraction = 0f;
		this.sections = rebuilt;
		this.queueRows = queue;
		if ((executor == null) || (this.sheet == Sheet.NONE)) {
			this.queueCount = 0;
			this.queueCounts[0] = 0;
			this.queueCounts[1] = 0;
			this.queueCounts[2] = 0;
			this.cells = built;
			return built;
		}
		final List<TicketState> states = tickets(executor);
		this.countPlan(states);
		final int fit = queueRowsFit();
		this.queueFirstRow = MacroLayout.clampFirstRow(this.queueFirstRow, states.size(), fit);
		final int last = Math.min(states.size(), this.queueFirstRow + fit);
		for (int i = this.queueFirstRow; i < last; i++) {
			queue.add(queueRow(states.get(i), i - this.queueFirstRow));
		}
		float y = bodyTopDp() + this.scrollDp;
		final int columns = columns();
		for (final Block block : blocks(executor)) {
			final Section section = new Section(block.label);
			section.labelTopDp = y;
			rebuilt.add(section);
			y -= LABEL;
			final int rows = ((block.rawcodes.size() + columns) - 1) / columns;
			addAvailable(built, block.rawcodes, y, columns, executor);
			y -= MacroLayout.rowsHeightDp(rows) + SECTION_GAP;
		}
		this.gridContentDp = bodyTopDp() - y;
		supplyReport(executor);
		this.cells = built;
		return built;
	}

	/** What the whole plan is made of: tickets, and how many of them are ready, waiting, or stuck. */
	private void countPlan(final List<TicketState> states) {
		this.queueCount = states.size();
		this.queueCounts[0] = 0;
		this.queueCounts[1] = 0;
		this.queueCounts[2] = 0;
		for (final TicketState state : states) {
			if (state.isStuck()) {
				this.queueCounts[2]++;
			}
			else if (state.isReady()) {
				this.queueCounts[0]++;
			}
			else {
				this.queueCounts[1]++;
			}
		}
	}

	/** The tickets of the plan in the order the executor buys them, with the ones added since the last pass in place. */
	/**
	 * The plan as the queue draws it: one entry per ticket in the plan, in the plan's order, each with the state the
	 * executor last published for it.
	 * <p>
	 * The plan is the source, not the states. Building this from {@code getStates()} instead meant a removed ticket was
	 * still drawn until the next pass published new states -- the row you had just deleted stayed on the sheet, which is
	 * exactly how it was reported. A ticket with no state yet (added since the last pass) has nothing to wait for, so a
	 * ready one stands in until the executor speaks.
	 */
	static List<TicketState> planStates(final List<MacroTicket> plan, final List<TicketState> states) {
		final List<TicketState> ordered = new ArrayList<>(plan.size());
		for (int i = 0; i < plan.size(); i++) {
			final MacroTicket ticket = plan.get(i);
			TicketState found = null;
			for (final TicketState state : states) {
				if (state.getTicket() == ticket) {
					found = state;
					break;
				}
			}
			ordered.add((found != null) ? found : TicketState.ready(i, ticket));
		}
		return ordered;
	}

	private List<TicketState> tickets(final MacroPlanExecutor executor) {
		return planStates(executor.getPlan().getTickets(), executor.getStates());
	}

	/**
	 * The blocks of icons the open tab offers: a base's sheet is buildings and researches, a hall's is one flat list of
	 * what it trains -- no grouping on the units sheet, because a train list is already one kind of thing.
	 */
	private List<Block> blocks(final MacroPlanExecutor executor) {
		final List<Block> blocks = new ArrayList<>();
		final List<War3ID> available = executor.available(this.sheet == Sheet.ARMY);
		if (this.sheet == Sheet.ARMY) {
			blocks.add(new Block("UNITS - WHAT YOUR HALLS TRAIN", available));
			return blocks;
		}
		final List<War3ID> buildings = new ArrayList<>();
		final List<War3ID> research = new ArrayList<>();
		for (final War3ID rawcode : available) {
			// A research's button is an upgrade button and has no unit at all; anything else the build list offers is a
			// structure, which is why this asks the upgrade data first.
			(isResearch(rawcode) ? research : buildings).add(rawcode);
		}
		blocks.add(new Block("BUILDINGS - WHAT YOU CAN PUT DOWN", buildings));
		blocks.add(new Block("UPGRADES - RESEARCH AND TIERS", research));
		return blocks;
	}

	/** One ticket's row: the number, the name, what it is waiting for, and the way to take it out. */
	private Cell queueRow(final TicketState state, final int slot) {
		final Cell row = new Cell();
		row.row = true;
		row.rawcode = state.getTicket().getRawcode();
		row.kind = state.getTicket().getKind();
		row.index = state.getNumber();
		// People count from one; the plan counts from zero. The row prints the first and edits with the second.
		row.number = row.index + 1;
		row.name = nameOf(row.rawcode, row.kind);
		row.stuck = state.isStuck();
		row.pending = state.isPending();
		row.ready = state.isReady();
		row.waiting = !state.isStuck() && !state.isPending() && !state.isAffordable();
		row.status = MacroStatusLine.of(state, this::nameOf);
		row.leftDp = bodyLeftDp();
		row.widthDp = MacroLayout.QUEUE_WIDTH;
		row.heightDp = MacroLayout.ROW;
		row.bottomDp = queueRowsTopDp() - MacroLayout.queueRowTopDp(slot) - MacroLayout.ROW;
		return row;
	}

	private void addAvailable(final List<Cell> into, final List<War3ID> rawcodes, final float firstRowTopDp,
			final int columns, final MacroPlanExecutor executor) {
		for (int i = 0; i < rawcodes.size(); i++) {
			final War3ID rawcode = rawcodes.get(i);
			final Cell cell = new Cell();
			cell.rawcode = rawcode;
			cell.owned = executor.ownedCount(rawcode);
			final Stuck locked = executor.lockOf(rawcode);
			cell.locked = locked != null;
			cell.status = (locked == null) ? "" : MacroStatusLine.of(locked, this::nameOf);
			cell.widthDp = MacroLayout.CELL;
			cell.heightDp = MacroLayout.CELL;
			final int column = i % columns;
			final int row = i / columns;
			cell.leftDp = gridLeftDp() + (column * (MacroLayout.CELL + MacroLayout.GAP));
			cell.bottomDp = firstRowTopDp - MacroLayout.rowTopDp(row) - MacroLayout.CELL;
			into.add(cell);
		}
	}

	private boolean visible(final Cell cell) {
		if (cell.row) {
			return (cell.bottomDp >= (queueRowsBottomDp() - 0.01f)) && (cell.topDp() <= (queueRowsTopDp() + 0.01f));
		}
		return (cell.bottomDp >= bodyBottomDp()) && (cell.topDp() <= bodyTopDp()) && (cell.leftDp >= gridLeftDp())
				&& (cell.rightDp() <= (bodyRightDp() + 0.01f));
	}
	// ------------------------------------------------------------------ drawing

	void render(final SpriteBatch batch, final ShapeRenderer shapes, final MacroPlanExecutor executor) {
		layoutInterface();
		this.lastExecutor = executor;
		logGeometry(executor);
		if (this.sheet == Sheet.NONE) {
			drawButtons(batch, shapes, executor);
			drawFoodBadge(batch, shapes);
			return;
		}
		final List<Cell> cells = cells(executor);
		batch.end();
		shapes.setProjectionMatrix(batch.getProjectionMatrix());
		Gdx.gl.glEnable(GL20.GL_BLEND);
		shapes.begin(ShapeType.Filled);
		drawPanel(shapes);
		drawFrames(shapes, cells);
		shapes.end();
		batch.begin();
		drawIcons(batch, cells);
		batch.end();
		shapes.begin(ShapeType.Filled);
		drawChips(shapes, cells);
		shapes.end();
		batch.begin();
		drawText(batch, cells, executor);
		Gdx.gl.glDisable(GL20.GL_BLEND);
		drawFoodBadge(batch, shapes);
	}

	private void drawButtons(final SpriteBatch batch, final ShapeRenderer shapes, final MacroPlanExecutor executor) {
		final BitmapFont title = titleFont();
		// Three passes: the rings, then the art, then the badges. Each needs the batch in its own state, and a number
		// drawn under the frame it belongs to is a number nobody sees.
		batch.end();
		shapes.setProjectionMatrix(batch.getProjectionMatrix());
		shapes.begin(ShapeType.Filled);
		Gdx.gl.glEnable(GL20.GL_BLEND);
		ring(shapes, Sheet.BUILD);
		ring(shapes, Sheet.ARMY);
		shapes.end();
		Gdx.gl.glDisable(GL20.GL_BLEND);
		batch.begin();
		drawFace(batch, Sheet.BUILD, executor);
		drawFace(batch, Sheet.ARMY, executor);
		batch.end();
		shapes.begin(ShapeType.Filled);
		Gdx.gl.glEnable(GL20.GL_BLEND);
		badgeFrame(shapes, Sheet.BUILD, count(executor, false));
		badgeFrame(shapes, Sheet.ARMY, count(executor, true));
		shapes.end();
		Gdx.gl.glDisable(GL20.GL_BLEND);
		batch.begin();
		if (title == null) {
			return;
		}
		badgeNumber(batch, title, Sheet.BUILD, count(executor, false));
		badgeNumber(batch, title, Sheet.ARMY, count(executor, true));
	}

	/** The ring the art sits in: gold, then the panel's own dark 2dp inside, which the art's own circle covers. */
	private void ring(final ShapeRenderer shapes, final Sheet which) {
		final float cx = sx(buttonCentreX());
		final float cy = sy(buttonCentreY(which));
		final float radius = dp(BUTTON_RADIUS);
		shapes.setColor(GOLD);
		shapes.circle(cx, cy, radius, 32);
		shapes.setColor(PANEL_COLOR);
		shapes.circle(cx, cy, radius - dp(2f), 32);
	}

	/**
	 * The art, cut to the same circle as the ring it sits in.
	 * <p>
	 * Warcraft's art is square, so the circle is a masked copy of the icon rather than a frame drawn around a square:
	 * the same {@link HeroTrayIcons} the skill arc uses, with the same feathered edge, which is why the two now read as
	 * one family of button. The panel keeps its own cache instead of borrowing the tray's -- two icons are not worth a
	 * wire between them.
	 */
	private void drawFace(final SpriteBatch batch, final Sheet which, final MacroPlanExecutor executor) {
		final Texture art = buttonArt(which, executor);
		if (art == null) {
			return;
		}
		final float cx = sx(buttonCentreX());
		final float cy = sy(buttonCentreY(which));
		final float side = (2f * dp(BUTTON_RADIUS)) - dp(4f);
		batch.setColor(1f, 1f, 1f, 1f);
		batch.draw(art, cx - (side / 2f), cy - (side / 2f), side, side);
	}

	/**
	 * The badge, on the ring's shoulder: a small gold circle with the count in it.
	 * <p>
	 * It is a circle because the button is one: a square badge on a round ring was the same shape clash, one size down.
	 */
	private void badgeFrame(final ShapeRenderer shapes, final Sheet which, final int count) {
		if (count < 0) {
			return;
		}
		final float x = sx(buttonCentreX() + BUTTON_RADIUS - 5f);
		final float y = sy(buttonCentreY(which) + BUTTON_RADIUS - 5f);
		final float radius = dp(8f);
		shapes.setColor(GOLD);
		shapes.circle(x, y, radius, 20);
		shapes.setColor(PANEL_COLOR);
		shapes.circle(x, y, radius - dp(1.5f), 20);
	}

	private void badgeNumber(final SpriteBatch batch, final BitmapFont title, final Sheet which, final int count) {
		if (count < 0) {
			return;
		}
		title.setColor(GOLD);
		centred(batch, title, Integer.toString(count), sx(buttonCentreX() + BUTTON_RADIUS - 5f),
				sy(buttonCentreY(which) + BUTTON_RADIUS - 8f));
	}

	/**
	 * The icon of the first thing on the sheet this button opens: what the button is for, drawn rather than named.
	 * <p>
	 * Fetched on the frame that first asks for it, not on the sheet's own rebuild beat. The buttons are drawn before the
	 * sheet is ever opened, so waiting for a rebuild left them as bare rings -- two black holes -- until something else
	 * happened to rebuild the sheet, which is how they were reported. A failed lookup is retried once a second, so a
	 * mission whose icons are not loaded yet fills in by itself.
	 */
	private Texture buttonArt(final Sheet which, final MacroPlanExecutor executor) {
		if (which == Sheet.NONE) {
			return null;
		}
		final Texture cached = (which == Sheet.ARMY) ? this.artArmy : this.artBuild;
		if ((cached != null) || (executor == null)) {
			return cached;
		}
		if (TimeUtils.millis() < this.artRetryAtMs) {
			return null;
		}
		this.artRetryAtMs = TimeUtils.millis() + 1000L;
		if (this.icons == null) {
			this.icons = new HeroTrayIcons(this.ui.dataSource);
		}
		if (this.artBuild == null) {
			this.artBuild = firstMasked(executor.available(false));
		}
		if (this.artArmy == null) {
			this.artArmy = firstMasked(executor.available(true));
		}
		return (which == Sheet.ARMY) ? this.artArmy : this.artBuild;
	}

	private Texture firstMasked(final List<War3ID> rawcodes) {
		for (final War3ID rawcode : rawcodes) {
			final IconUI icon = iconUI(rawcode, MacroTicketKind.BUILD);
			if (icon == null) {
				continue;
			}
			final Texture masked = this.icons.masked(icon.getIconPath());
			if (masked != null) {
				return masked;
			}
		}
		return null;
	}


	private void drawPanel(final ShapeRenderer shapes) {
		final float leftEdge = sx(panelLeftDp());
		final float rightEdge = sx(panelRightDp());
		final float bottomEdge = sy(panelBottomDp());
		final float top = sy(panelTopDp());
		shapes.setColor(GOLD);
		shapes.rect(leftEdge, bottomEdge, rightEdge - leftEdge, top - bottomEdge);
		shapes.setColor(PANEL_COLOR);
		shapes.rect(leftEdge + dp(1f), bottomEdge + dp(1f), (rightEdge - leftEdge) - dp(2f),
				(top - bottomEdge) - dp(2f));
		shapes.setColor(HEADER_COLOR);
		shapes.rect(leftEdge + dp(1f), sy(headerBottomDp()), (rightEdge - leftEdge) - dp(2f),
				sy(panelTopDp()) - sy(headerBottomDp()) - dp(1f));
		// The two tabs, the active one filled: this is the only way to change sheets once open.
		tab(shapes, Sheet.BUILD);
		tab(shapes, Sheet.ARMY);
		// The supply line: a bar that fills with food, and the chip that stops the base buying headroom.
		shapes.setColor(CELL_COLOR);
		shapes.rect(sx(foodBarLeftDp()), sy(geometry().barTop()),
				dp(FOOD_BAR), dp(FOOD_BAR_HEIGHT));
		shapes.setColor(GOLD_DIM);
		shapes.rect(sx(foodBarLeftDp()), sy(geometry().barTop()),
				dp(FOOD_BAR * this.foodFraction), dp(FOOD_BAR_HEIGHT));
		shapes.setColor(insidePaused() ? AMBER : CELL_COLOR);
		shapes.rect(sx(pauseLeftDp()), sy(tabBottomDp()), dp(PAUSE_CHIP), dp(CHIP_HEIGHT));
		shapes.setColor(CELL_COLOR);
		shapes.rect(sx(closeLeftDp()), sy(tabBottomDp()), dp(CHIP_HEIGHT), dp(CHIP_HEIGHT));
		if (gridOverflows()) {
			shapes.setColor(CHIP);
			shapes.rect(sx(geometry().gridPagerLeft(false)), sy(geometry().gridPagerBottom()), dp(MacroLayout.PAGER),
					dp(MacroLayout.PAGER));
			shapes.rect(sx(geometry().gridPagerLeft(true)), sy(geometry().gridPagerBottom()), dp(MacroLayout.PAGER),
					dp(MacroLayout.PAGER));
		}
		if (queueOverflows()) {
			shapes.setColor(CHIP);
			shapes.rect(sx(geometry().queuePagerLeft(false)), sy(geometry().queuePagerBottom()), dp(MacroLayout.PAGER),
					dp(MacroLayout.PAGER));
			shapes.rect(sx(geometry().queuePagerLeft(true)), sy(geometry().queuePagerBottom()), dp(MacroLayout.PAGER),
					dp(MacroLayout.PAGER));
		}
	}

	private void tab(final ShapeRenderer shapes, final Sheet which) {
		if (this.sheet != which) {
			return;
		}
		shapes.setColor(GOLD_DIM);
		shapes.rect(sx(tabLeftDp(which)), sy(tabBottomDp()), dp(TAB_WIDTH), dp(tabHeightDp()));
	}

	/** Every cell's frame, and the strip a queue row sits on: the state of a ticket is the colour down its left edge. */
	private void drawFrames(final ShapeRenderer shapes, final List<Cell> shown) {
		for (final Cell row : queue()) {
			if (!visible(row)) {
				continue;
			}
			shapes.setColor(ROW_COLOR);
			shapes.rect(sx(row.leftDp), sy(row.bottomDp), dp(row.widthDp), dp(row.heightDp));
			shapes.setColor(frameColor(row));
			shapes.rect(sx(row.leftDp), sy(row.bottomDp), dp(ROW_EDGE), dp(row.heightDp));
		}
		for (final Cell cell : shown) {
			if (!visible(cell)) {
				continue;
			}
			shapes.setColor(frameColor(cell));
			shapes.rect(sx(cell.leftDp), sy(cell.bottomDp), dp(cell.widthDp), dp(cell.heightDp));
			shapes.setColor(CELL_COLOR);
			shapes.rect(sx(cell.leftDp) + dp(1f), sy(cell.bottomDp) + dp(1f), dp(cell.widthDp) - dp(2f),
					dp(cell.heightDp) - dp(2f));
		}
	}

	private Color frameColor(final Cell cell) {
		if (cell.stuck) {
			return DANGER;
		}
		if (cell.pending) {
			return AMBER;
		}
		if (cell.ready) {
			return GOLD;
		}
		if (cell.waiting) {
			return GOLD_DIM;
		}
		return CELL_COLOR;
	}

	private void drawIcons(final SpriteBatch batch, final List<Cell> shown) {
		batch.setColor(Color.WHITE);
		for (final Cell row : queue()) {
			if (!visible(row)) {
				continue;
			}
			final Texture icon = iconOf(row.rawcode, row.kind);
			if (icon == null) {
				continue;
			}
			batch.setColor(row.locked ? LOCKED_TINT : Color.WHITE);
			batch.draw(icon, sx(row.iconLeftDp()), sy(row.bottomDp + ((row.heightDp - ROW_ICON) / 2f)),
					dp(ROW_ICON), dp(ROW_ICON));
		}
		for (final Cell cell : shown) {
			if (!visible(cell)) {
				continue;
			}
			final Texture icon = iconOf(cell.rawcode, MacroTicketKind.BUILD);
			if (icon == null) {
				continue;
			}
			batch.setColor(cell.locked ? LOCKED_TINT : Color.WHITE);
			batch.draw(icon, sx(cell.leftDp) + dp(1f), sy(cell.bottomDp) + dp(1f), dp(cell.widthDp) - dp(2f),
					dp(cell.heightDp) - dp(2f));
		}
		batch.setColor(Color.WHITE);
	}

	/** The owned count in an icon's corner: what you have, which the queue's rows do not need to say again. */
	private void drawChips(final ShapeRenderer shapes, final List<Cell> shown) {
		for (final Cell cell : shown) {
			if (!visible(cell) || (cell.owned <= 0)) {
				continue;
			}
			shapes.setColor(CHIP);
			shapes.rect(sx(cell.rightDp() - 19f), sy(cell.bottomDp + 1f), dp(18f), dp(14f));
		}
	}

	private void drawText(final SpriteBatch batch, final List<Cell> shown, final MacroPlanExecutor executor) {
		final BitmapFont title = titleFont();
		final BitmapFont caption = captionFont();
		final BitmapFont chip = chipFont();
		if ((title == null) || (caption == null) || (chip == null)) {
			return;
		}
		// The header.
		title.setColor(this.sheet == Sheet.BUILD ? TEXT : SUB);
		centred(batch, title, "BUILD", sx(tabLeftDp(Sheet.BUILD) + (TAB_WIDTH / 2f)),
				sy(tabBottomDp() + CHIP_TEXT));
		title.setColor(this.sheet == Sheet.ARMY ? TEXT : SUB);
		centred(batch, title, "UNITS", sx(tabLeftDp(Sheet.ARMY) + (TAB_WIDTH / 2f)),
				sy(tabBottomDp() + CHIP_TEXT));
		title.setColor(GOLD);
		centred(batch, title, "x", sx(closeLeftDp() + (CHIP_HEIGHT / 2f)), sy(tabBottomDp() + CHIP_TEXT));
		chip.setColor(this.foodFraction >= 1f ? DANGER : SUB);
		rightAligned(batch, chip, this.foodText, sx(foodTextRightDp()), sy(tabBottomDp() + CHIP_TEXT),
				dp(FOOD_TEXT));
		chip.setColor(insidePaused() ? TEXT : SUB);
		centred(batch, chip, insidePaused() ? "supply paused" : "hold supply",
				sx(pauseLeftDp() + (PAUSE_CHIP / 2f)), sy(tabBottomDp() + CHIP_TEXT));
		// The queue's label, its tally, and its rows.
		caption.setColor(SUB);
		draw(batch, caption, "ORDER - WHAT HAPPENS NEXT", sx(bodyLeftDp()), sy(queueRowsTopDp() + LABEL - 3f),
				dp(MacroLayout.QUEUE_WIDTH));
		caption.setColor(SUB);
		draw(batch, caption, tally(), sx(bodyLeftDp()), sy(queueTallyTopDp() + 7f),
				dp(MacroLayout.QUEUE_WIDTH) - (queueOverflows() ? (MacroLayout.RANGE_WIDTH + 62f) : 0f));
		for (final Cell row : queue()) {
			if (!visible(row)) {
				continue;
			}
			chip.setColor(GOLD);
			rightAligned(batch, chip, Integer.toString(row.number), sx(row.numberRightDp()),
					sy(row.bottomDp + 22f), dp(20f));
			title.setColor(TEXT);
			draw(batch, title, row.name, sx(row.textLeftDp()), sy(row.bottomDp + 19f),
					dp(row.removeLeftDp() - row.textLeftDp() - 4f));
			caption.setColor(row.stuck ? DANGER : SUB);
			draw(batch, caption, row.status, sx(row.textLeftDp()), sy(row.bottomDp + 8f),
					dp(row.removeLeftDp() - row.textLeftDp() - 4f));
			title.setColor(DANGER);
			centred(batch, title, "x", sx(row.removeLeftDp() + (ROW_REMOVE / 2f)), sy(row.bottomDp + 21f));
		}
		// The blocks of icons on the right, each under its own label.
		for (final Section section : sections()) {
			label(batch, caption, section.label, section.labelTopDp);
		}
		if (executor == null) {
			return;
		}
		for (final Cell cell : shown) {
			if (!visible(cell) || (cell.owned <= 0)) {
				continue;
			}
			chip.setColor(SUB);
			rightAligned(batch, chip, Integer.toString(cell.owned), sx(cell.rightDp() - 2f),
					sy(cell.bottomDp + 12f), dp(18f));
		}
		// One line along the bottom: what the plan is doing, and -- after a tap -- what was just done.
		caption.setColor(this.info.isEmpty() ? SUB : GOLD);
		draw(batch, caption, this.info.isEmpty() ? summary(executor) : this.info, sx(panelLeftDp() + 10f),
				sy(panelBottomDp() + INFO - 3f), dp(panelRightDp() - panelLeftDp() - (gridOverflows() ? 58f : 20f)));
		if (gridOverflows()) {
			pager(batch, chip, caption, geometry().gridRangeRight(), geometry().gridPagerLeft(false),
					geometry().gridPagerBottom(), gridRange(shown));
		}
		if (queueOverflows()) {
			pager(batch, chip, caption, geometry().queueRangeRight(), geometry().queuePagerLeft(false),
					geometry().queuePagerBottom(), queueRange());
		}
	}

	/**
	 * A pager: "8-19 of 27" against its two chips, each chip a 26dp square with a gold border and the arrow in it. The
	 * range is the part that tells the player there is more; the chips were 12dp glyphs with no frame, and a list with no
	 * visible end read as the whole list.
	 */
	private void pager(final SpriteBatch batch, final BitmapFont chip, final BitmapFont caption,
			final float rangeRightDp, final float firstChipLeftDp, final float bottomDp, final String range) {
		caption.setColor(SUB);
		rightAligned(batch, caption, range, sx(rangeRightDp), sy(bottomDp + 8f), dp(MacroLayout.RANGE_WIDTH));
		chip.setColor(GOLD);
		final float size = MacroLayout.PAGER;
		final String[] marks = { "^", "v" };
		for (int i = 0; i < 2; i++) {
			final float left = firstChipLeftDp + (i * (size + 4f));
			centred(batch, chip, marks[i], sx(left + (size / 2f)), sy(bottomDp + 18f));
		}
	}

	/** "9 of 27": how many of the sheet's icons are on screen, so a block that continues below says so. */
	private String gridRange(final List<Cell> shown) {
		int onScreen = 0;
		for (final Cell cell : shown) {
			if (visible(cell)) {
				onScreen++;
			}
		}
		return (onScreen >= shown.size()) ? Integer.toString(shown.size()) : (onScreen + " of " + shown.size());
	}

	/** "1-7 of 22": the page of the plan on screen, and how long the plan is. */
	private String queueRange() {
		final int fit = queueRowsFit();
		final int first = Math.min(this.queueFirstRow + 1, Math.max(1, this.queueCount));
		final int last = Math.min(this.queueFirstRow + fit, this.queueCount);
		return first + "-" + last + " of " + this.queueCount;
	}

	private void label(final SpriteBatch batch, final BitmapFont font, final String text, final float topDp) {
		if ((topDp <= bodyBottomDp()) || (topDp > bodyTopDp())) {
			return;
		}
		font.setColor(SUB);
		draw(batch, font, text, sx(gridLeftDp()), sy(topDp - 2f), dp(gridWidthDp()));
	}

	/** What the plan is made of, in the sketch's words: how many tickets, and how many are about to be bought. */
	private String tally() {
		if (this.queueCount == 0) {
			return "empty - the plan does nothing";
		}
		return this.queueCount + " tickets - " + this.queueCounts[0] + " ready, " + this.queueCounts[1] + " waiting, "
				+ this.queueCounts[2] + " stuck";
	}

	/** The line along the bottom while nothing was tapped: what the plan is, at a glance. */
	private String summary(final MacroPlanExecutor executor) {
		if (executor == null) {
			return "";
		}
		if (!executor.isSeeded()) {
			return "no base yet - the plan starts when you have one";
		}
		return this.queueCount + " in the plan - tap a row to bring it one step sooner, hold it to push it back";
	}

	/** The food the base is using, as the sketch's bar and number say it: headroom is what the supply line buys. */
	private void supplyReport(final MacroPlanExecutor executor) {
		if ((this.ui == null) || (this.ui.war3MapViewer == null) || (this.ui.war3MapViewer.simulation == null)) {
			return;
		}
		final CPlayer player = this.ui.war3MapViewer.simulation
				.getPlayer(this.ui.war3MapViewer.getLocalPlayerIndex());
		if (player == null) {
			return;
		}
		final int used = player.getFoodUsed();
		final int cap = player.getFoodCapLimit();
		this.foodText = "food " + used + "/" + cap;
		this.foodFraction = (cap <= 0) ? 0f : Math.min(1f, used / (float) cap);
	}

	private boolean insidePaused() {
		return (this.lastExecutor != null) && this.lastExecutor.isSupplyPaused();
	}

	/**
	 * The dot on the resource bar while the supply line is paused: with the sheet closed that is the only signal that the
	 * base is not doing something the player asked it to, and the food number is where they would look.
	 */
	private void drawFoodBadge(final SpriteBatch batch, final ShapeRenderer shapes) {
		if (!insidePaused() || (this.ui.resourceBarSupplyText == null) || !this.ui.resourceBarSupplyText.isVisible()) {
			return;
		}
		final Rectangle bounds = ((AbstractRenderableFrame) this.ui.resourceBarSupplyText).getRenderBounds();
		if (bounds == null) {
			return;
		}
		final float pulse = 0.5f + (0.5f * (float) Math.abs(Math.sin(((TimeUtils.millis() % 1400L) / 1400.0) * Math.PI)));
		batch.end();
		shapes.setProjectionMatrix(batch.getProjectionMatrix());
		shapes.begin(ShapeType.Filled);
		Gdx.gl.glEnable(GL20.GL_BLEND);
		shapes.setColor(BADGE_PULSE.r, BADGE_PULSE.g, BADGE_PULSE.b, pulse);
		shapes.circle(bounds.x + bounds.width + dp(6f), bounds.y + (bounds.height * 0.55f), dp(3.5f), 12);
		shapes.end();
		Gdx.gl.glDisable(GL20.GL_BLEND);
		batch.begin();
	}
	// ------------------------------------------------------------------ text helpers

	private void draw(final SpriteBatch batch, final BitmapFont font, final String text, final float x, final float y,
			final float maxWidth) {
		if (text.isEmpty()) {
			return;
		}
		if (width(font, text) > maxWidth) {
			int end = text.length();
			while ((end > 1) && (width(font, text.substring(0, end)) > maxWidth)) {
				end--;
			}
			digits(batch, font, text.substring(0, end), x, y);
			return;
		}
		digits(batch, font, text, x, y);
	}

	/**
	 * Text drawn a character at a time, with every digit given the same advance.
	 * <p>
	 * The game's font gives {@code 1} almost no advance, so "19 tickets" prints as the 1 on top of the 9 -- the same
	 * defect that draws "10" in the resource bar with the digits overlapping, which is the game's own HUD and not this
	 * panel. Every number here is a count, a page range or a price, so the digits are set on a fixed advance taken from
	 * {@code 0}: a column of numbers lines up, and a 1 can never sit on the digit after it.
	 */
	private void digits(final SpriteBatch batch, final BitmapFont font, final String text, final float x,
			final float y) {
		float at = x;
		for (int i = 0; i < text.length(); i++) {
			final char c = text.charAt(i);
			final GlyphLayout glyph = glyph(font, c);
			font.draw(batch, glyph, at, y);
			at += Character.isDigit(c) ? digitAdvance(font) : glyph.width;
		}
	}

	/** One digit's width: the widest of them, so no digit can reach into the one after it. */
	private float digitAdvance(final BitmapFont font) {
		if ((this.digitFont == font) && (this.digitWidth > 0f)) {
			return this.digitWidth;
		}
		this.digitFont = font;
		this.digitWidth = 0f;
		for (int d = 0; d <= 9; d++) {
			this.layout.setText(font, Integer.toString(d));
			this.digitWidth = Math.max(this.digitWidth, this.layout.width);
		}
		return this.digitWidth;
	}

	/** The width text takes at the panel's own spacing: digits on their fixed advance, the rest as the font sets them. */
	private float width(final BitmapFont font, final String text) {
		float total = 0f;
		for (int i = 0; i < text.length(); i++) {
			final char c = text.charAt(i);
			total += Character.isDigit(c) ? digitAdvance(font) : glyph(font, c).width;
		}
		return total;
	}

	/** One character, laid out once per font. */
	private GlyphLayout glyph(final BitmapFont font, final char c) {
		Map<Character, GlyphLayout> laidOut = this.glyphs.get(font);
		if (laidOut == null) {
			laidOut = new HashMap<>();
			this.glyphs.put(font, laidOut);
		}
		GlyphLayout glyph = laidOut.get(c);
		if (glyph == null) {
			glyph = new GlyphLayout(font, String.valueOf(c));
			laidOut.put(c, glyph);
		}
		return glyph;
	}

	private void rightAligned(final SpriteBatch batch, final BitmapFont font, final String text, final float rightX,
			final float y, final float maxWidth) {
		if (text.isEmpty()) {
			return;
		}
		digits(batch, font, text, rightX - Math.min(width(font, text), maxWidth), y);
	}

	private void centred(final SpriteBatch batch, final BitmapFont font, final String text, final float centreX,
			final float y) {
		digits(batch, font, text, centreX - (width(font, text) / 2f), y);
	}

	private BitmapFont chipFont() {
		final int pixels = Math.max(7, Math.round(this.unit * 10f));
		if ((this.chipFont != null) && (this.chipPx == pixels)) {
			return this.chipFont;
		}
		this.chipPx = pixels;
		this.glyphs.clear();
		this.chipFont = SessionResources.track(this.ui.rootFrame.generateFont(fontSize(pixels)));
		return this.chipFont;
	}

	private BitmapFont captionFont() {
		final int pixels = Math.max(7, Math.round(this.unit * 9f));
		if ((this.captionFont != null) && (this.captionPx == pixels)) {
			return this.captionFont;
		}
		this.captionPx = pixels;
		this.glyphs.clear();
		this.captionFont = SessionResources.track(this.ui.rootFrame.generateFont(fontSize(pixels)));
		return this.captionFont;
	}

	private BitmapFont titleFont() {
		final int pixels = Math.max(8, Math.round(this.unit * 11f));
		if ((this.titleFont != null) && (this.titlePx == pixels)) {
			return this.titleFont;
		}
		this.titlePx = pixels;
		this.glyphs.clear();
		this.titleFont = SessionResources.track(this.ui.rootFrame.generateFont(fontSize(pixels)));
		return this.titleFont;
	}

	/** GameUI.generateFont takes its size in the interface's 0.8 by 0.6 space, not in pixels. */
	private float fontSize(final int pixels) {
		final float minHeight = Math.max(1f, this.ui.uiViewport.getMinWorldHeight());
		return (pixels / minHeight) * 0.6f;
	}

	// ------------------------------------------------------------------ input

	/**
	 * A tap: the two buttons while the panel is closed, and inside the sheet -- a row sooner, a row's x out, an icon
	 * added, sheet, close, page, pause. Every tap inside the open panel is eaten, even on an empty part of it, so a
	 * stray thumb cannot click the world through it.
	 */
	boolean tap(final float worldX, final float worldY, final MacroPlanExecutor executor) {
		layoutInterface();
		this.lastExecutor = executor;
		if (this.scrollTravelDp > 6f) {
			// The finger arrived by dragging the list: the lift is the end of a scroll, not a tap on whatever row it
			// happened to stop over. Removing a ticket because a scroll ended on it would be the worst kind of surprise.
			this.scrollTravelDp = 0f;
			return true;
		}
		final float x = xDp(worldX);
		final float y = yDp(worldY);
		if (this.sheet == Sheet.NONE) {
			if (insideButton(x, y, Sheet.BUILD)) {
				open(Sheet.BUILD);
				return true;
			}
			if (insideButton(x, y, Sheet.ARMY)) {
				open(Sheet.ARMY);
				return true;
			}
			logNearMiss(x, y);
			return false;
		}
		if (!insidePanel(x, y)) {
			return false;
		}
		if (insideClose(x, y)) {
			this.sheet = Sheet.NONE;
			this.cells = null;
			this.info = "";
			return true;
		}
		if (insideTab(x, y, Sheet.BUILD)) {
			open(Sheet.BUILD);
			return true;
		}
		if (insideTab(x, y, Sheet.ARMY)) {
			open(Sheet.ARMY);
			return true;
		}
		if (insidePause(x, y)) {
			if (executor != null) {
				executor.setSupplyPaused(!executor.isSupplyPaused());
				this.info = executor.isSupplyPaused() ? "supply paused - no farms or wells are ordered" : "supply resumed";
			}
			return true;
		}
		if (insideQueueArrow(x, y, false)) {
			pageQueue(-1);
			return true;
		}
		if (insideQueueArrow(x, y, true)) {
			pageQueue(1);
			return true;
		}
		if (insideArrow(x, y, false)) {
			page(-1);
			return true;
		}
		if (insideArrow(x, y, true)) {
			page(1);
			return true;
		}
		for (final Cell row : queue()) {
			if (!visible(row) || !row.inside(x, y)) {
				continue;
			}
			if (executor == null) {
				return true;
			}
			if (row.onRemove(x, y)) {
				executor.removeAt(row.index);
				this.info = row.name + " - removed";
				this.cells = null;
				return true;
			}
			final boolean moved = executor.sooner(row.index);
			this.info = row.name + (moved ? " - now " + row.number : " - already first")
					+ (row.status.isEmpty() ? "" : ", " + row.status);
			this.cells = null;
			return true;
		}
		for (final Cell cell : cells(executor)) {
			if (!visible(cell) || !cell.inside(x, y)) {
				continue;
			}
			if (executor == null) {
				return true;
			}
			final MacroTicket ticket = executor.addTicket(cell.rawcode);
			this.info = nameOf(cell.rawcode) + " - added at "
					+ (executor.getPlan().indexOf(ticket) + 1)
					+ (cell.status.isEmpty() ? "" : ", " + cell.status);
			this.cells = null;
			return true;
		}
		return true;
	}

	/** A long press on a row: it runs one number later. Anywhere else it means nothing, and is not eaten. */
	boolean longPress(final float worldX, final float worldY, final MacroPlanExecutor executor) {
		layoutInterface();
		this.lastExecutor = executor;
		if ((this.sheet == Sheet.NONE) || (executor == null)) {
			return false;
		}
		final float x = xDp(worldX);
		final float y = yDp(worldY);
		if (!insidePanel(x, y)) {
			return false;
		}
		for (final Cell row : queue()) {
			if (!visible(row) || !row.inside(x, y) || row.onRemove(x, y)) {
				continue;
			}
			final boolean moved = executor.later(row.index);
			this.info = row.name + (moved ? " - now " + (row.number + 1) : " - already last")
					+ (row.status.isEmpty() ? "" : ", " + row.status);
			this.cells = null;
			return true;
		}
		return false;
	}

	/**
	 * A thumb landed inside the sheet: the drag is the sheet's, not the stick's.
	 * <p>
	 * The queue and the icons are both longer than the column they are drawn in, and paging alone was reported as "the
	 * list is still not scrollable". A finger on the sheet can only plausibly mean the sheet, since the stick is under it
	 * and the hero cannot be steered through a modal anyway, so the drag scrolls whichever column it started in.
	 *
	 * @return true when this point belongs to the sheet, so the caller gives it the whole drag
	 */
	boolean beginScroll(final float worldX, final float worldY) {
		layoutInterface();
		final float x = xDp(worldX);
		final float y = yDp(worldY);
		if ((this.sheet == Sheet.NONE) || !insidePanel(x, y)) {
			return false;
		}
		final MacroLayout.Sheet sheet = geometry();
		final boolean inQueue = (x <= sheet.queueRight()) && (y >= sheet.rowsBottom()) && (y <= sheet.rowsTop());
		final boolean inGrid = (x >= sheet.gridLeft()) && (x <= sheet.bodyRight()) && (y >= sheet.bodyBottom())
				&& (y <= sheet.bodyTop());
		if (!inQueue && !inGrid) {
			// The header, the tabs and the footer are taps, not scrolls: a drag there is not the sheet's to keep.
			return false;
		}
		this.scrollQueue = inQueue;
		this.scrolling = true;
		this.scrollLastYDp = y;
		this.scrollAccDp = 0f;
		this.scrollTravelDp = 0f;
		return true;
	}

	/** The thumb moves: rows step under it in the queue, and the icons follow it in their column. */
	void dragScroll(final float worldX, final float worldY) {
		if (!this.scrolling) {
			return;
		}
		final float y = yDp(worldY);
		final float dy = y - this.scrollLastYDp;
		this.scrollLastYDp = y;
		this.scrollTravelDp += Math.abs(dy);
		if (this.scrollQueue) {
			this.scrollAccDp += dy;
			final int rows = MacroLayout.rowsForDrag(this.scrollAccDp);
			if (rows != 0) {
				this.scrollAccDp -= rows * (MacroLayout.ROW + MacroLayout.ROW_GAP);
				nudgeQueue(rows);
			}
			return;
		}
		// The icons are laid out from the scroll when the sheet is rebuilt, so the rebuild is what moves them. It is
		// throttled: a rebuild per finger sample would ask the engine for its state sixty times a second.
		this.scrollDp = MacroLayout.clampScroll(this.scrollDp + dy, this.gridContentDp, bodyHeightDp());
		if ((TimeUtils.millis() - this.scrollRebuildAtMs) >= 80L) {
			this.scrollRebuildAtMs = TimeUtils.millis();
			this.cells = null;
		}
	}

	void endScroll() {
		this.scrolling = false;
	}

	boolean scrolling() {
		return this.scrolling;
	}

	/** One row of the queue, for a drag. Paging a whole page is what the chips do; a finger moves one row at a time. */
	private void nudgeQueue(final int rows) {
		final int fit = queueRowsFit();
		final int moved = MacroLayout.clampFirstRow(this.queueFirstRow + rows, this.queueCount, fit);
		if (moved != this.queueFirstRow) {
			this.queueFirstRow = moved;
			this.cells = null;
		}
	}

	/** Whether the point is on the panel at all: the two buttons, or the sheet while it is open. */
	boolean contains(final float worldX, final float worldY) {
		layoutInterface();
		final float x = xDp(worldX);
		final float y = yDp(worldY);
		if (this.sheet != Sheet.NONE) {
			return insidePanel(x, y);
		}
		return insideButton(x, y, Sheet.BUILD) || insideButton(x, y, Sheet.ARMY);
	}

	private void open(final Sheet opened) {
		if (this.sheet != opened) {
			this.sheet = opened;
			this.scrollDp = 0f;
			this.info = "";
		}
		this.cells = null;
	}

	/** One page of the queue: whole rows only, and never a page past the last ticket. */
	private void pageQueue(final int direction) {
		final int fit = queueRowsFit();
		this.queueFirstRow = MacroLayout.clampFirstRow(this.queueFirstRow + (direction * fit), this.queueCount, fit);
		this.cells = null;
	}

	/** One page of the icons, only ever needed when a block is taller than the band it is drawn in. */
	private void page(final int direction) {
		cells(this.lastExecutor);
		final float step = Math.max(MacroLayout.CELL, bodyHeightDp() - MacroLayout.CELL);
		this.scrollDp = MacroLayout.clampScroll(this.scrollDp + (direction * step), this.gridContentDp, bodyHeightDp());
		this.cells = null;
	}

	private int count(final MacroPlanExecutor executor, final boolean army) {
		if ((executor == null) || !executor.isSeeded()) {
			return -1;
		}
		int count = 0;
		for (final MacroTicket ticket : executor.getPlan().getTickets()) {
			if ((ticket.getKind() == MacroTicketKind.TRAIN) == army) {
				count++;
			}
		}
		return count;
	}
	// ------------------------------------------------------------------ the panel's own log

	/** Once a minute, the numbers every tap is answered with: the first thing to read when a button stops answering. */
	private void logGeometry(final MacroPlanExecutor executor) {
		if (TimeUtils.millis() < this.geometryLoggedMs) {
			return;
		}
		this.geometryLoggedMs = TimeUtils.millis() + 60000L;
		Gdx.app.log(LOG_TAG,
				"panel: unit=" + this.unit + " left=" + this.left + " bottom=" + this.bottom + " screen="
						+ screenWidthDp() + "x" + screenHeightDp() + " buttons=" + buttonCentreX() + ","
						+ buttonCentreY(Sheet.BUILD) + "|" + buttonCentreY(Sheet.ARMY) + " seeded="
						+ ((executor == null) ? "no executor" : Boolean.toString(executor.isSeeded())));
	}

	/** A tap that aimed at a button and missed it: logged, because it is invisible in a screenshot and rare in play. */
	private void logNearMiss(final float xDp, final float yDp) {
		final double toBuild = Math.hypot(xDp - buttonCentreX(), yDp - buttonCentreY(Sheet.BUILD));
		final double toArmy = Math.hypot(xDp - buttonCentreX(), yDp - buttonCentreY(Sheet.ARMY));
		if ((toBuild > 60f) && (toArmy > 60f)) {
			return;
		}
		Gdx.app.log(LOG_TAG, "panel: a tap at dp " + xDp + "," + yDp + " missed the buttons at " + buttonCentreX() + ","
				+ buttonCentreY(Sheet.BUILD) + "/" + buttonCentreY(Sheet.ARMY));
	}

	// ------------------------------------------------------------------ what the icons are

	private MacroTicketKind kindOf(final Cell cell) {
		if ((this.lastExecutor == null) || (cell.number < 0)) {
			return MacroTicketKind.BUILD;
		}
		final MacroTicket ticket = this.lastExecutor.getPlan().get(cell.number);
		return (ticket == null) ? MacroTicketKind.BUILD : ticket.getKind();
	}

	private IconUI iconUI(final War3ID rawcode, final MacroTicketKind kind) {
		final AbilityDataUI dataUI = this.ui.war3MapViewer.getAbilityDataUI();
		if (dataUI == null) {
			return null;
		}
		if ((kind == MacroTicketKind.RESEARCH) || isResearch(rawcode)) {
			// The build sheet's available grid carries researches as well as structures, and a research's button is an
			// upgrade button: it has no unit button at all.
			return dataUI.getUpgradeUI(rawcode, 0);
		}
		return dataUI.getUnitUI(rawcode);
	}

	private boolean isResearch(final War3ID rawcode) {
		return (this.ui.war3MapViewer.simulation.getUpgradeData() != null)
				&& (this.ui.war3MapViewer.simulation.getUpgradeData().getType(rawcode) != null);
	}

	private Texture iconOf(final War3ID rawcode, final MacroTicketKind kind) {
		final IconUI icon = iconUI(rawcode, kind);
		return (icon == null) ? null : icon.getIcon();
	}

	/** The name a cell shows when it is tapped: the icon's own tooltip, which is the game's word for the unit. */
	private String nameOf(final War3ID rawcode) {
		return nameOf(rawcode, MacroTicketKind.BUILD);
	}

	/**
	 * A command card tooltip is markup, not a name: "Create |cffffcc00Moon Well|r" is the button that builds one. The words
	 * after the markup, with the verb the card puts in front of them, are what a player calls the thing.
	 */
	static String nameIn(final String tooltip) {
		final String plain = tooltip.replaceAll("\\|c[0-9a-fA-F]{8}", "").replace("|r", "").trim();
		for (final String verb : new String[] { "Create ", "Train ", "Research ", "Build ", "Upgrade ", "Learn " }) {
			if (plain.regionMatches(true, 0, verb, 0, verb.length())) {
				final String rest = plain.substring(verb.length()).trim();
				// "Upgrade to Strength of the Wild" and "Research to ...": the verb leaves a preposition behind.
				return rest.regionMatches(true, 0, "to ", 0, 3) ? rest.substring(3).trim() : rest;
			}
		}
		return plain;
	}

	private String nameOf(final War3ID rawcode, final MacroTicketKind kind) {
		final IconUI icon = iconUI(rawcode, kind);
		if ((icon != null) && (icon.getToolTip() != null) && !icon.getToolTip().isEmpty()) {
			final String name = nameIn(icon.getToolTip());
			if (!name.isEmpty()) {
				return name;
			}
		}
		return rawcode.asStringValue();
	}
}
