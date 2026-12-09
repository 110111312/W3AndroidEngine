package com.etheller.warsmash.viewer5.handlers.w3x.ui;

/**
 * The macro sheet's arithmetic, in dp: how many icons fit across a sheet of a given width, how tall a grid of rows is,
 * where a scroll stops, and every number the sheet is drawn and hit-tested with.
 * <p>
 * The panel draws and hit-tests with these numbers, so a mistake here is a cell nobody can tap -- which is exactly the
 * kind of bug a screenshot cannot show. {@link Sheet} is the sketch's geometry as data: one of them per frame, and the
 * drawing, the hit test, the test that holds the sheet against the sketch and the log a device prints all read it.
 */
final class MacroLayout {
	/**
	 * An icon in its cell, drawn edge to edge: the sketch's art is the cell, and 46dp is what eight of them measure
	 * across the column the queue leaves free on a 760dp phone.
	 */
	static final float ICON = 46f;
	static final float CELL = 46f;
	static final float GAP = 6f;
	static final float MARGIN = 8f;
	/** The queue down the left of the sheet: a name and its state need the width, and 276dp leaves eight icons over. */
	static final float QUEUE_WIDTH = 276f;
	/**
	 * One ticket's row: 30dp is a name over its state at the sheet's two smallest font sizes, and it holds seven rows in
	 * the height the sheet has between its header and its footer.
	 */
	static final float ROW = 30f;
	static final float ROW_GAP = 2f;
	/** The square a ticket's number sits in, and the one its minus sits in: both inside the cell's own bounds. */
	static final float CHIP = 15f;
	/**
	 * A pager chip, and the range beside it: "1-7 of 22". A list longer than the column it is drawn in has to say so --
	 * the seven rows of a twenty-ticket plan look like the whole plan otherwise -- and the chips have to be as tappable
	 * as a row, which 26dp is and the 12dp glyph they replaced was not.
	 */
	static final float PAGER = 26f;
	static final float RANGE_WIDTH = 54f;
	/**
	 * Air between the top of the hero tray and the lower of the two round macro buttons. The tray's learn badge is the
	 * topmost thing it draws, so a button sitting on that badge reads as part of the skill arc: the pair starts a clear
	 * 50dp above it instead of being tuned by eye against a screenshot.
	 */
	static final float BUTTON_AIR = 50f;
	/** Gap between the two round buttons, which stack up the interface's right edge. */
	static final float BUTTON_GAP = 8f;

	private MacroLayout() {
	}

	/** How many cells fit across a sheet of this width: whole cells only, and never fewer than one. */
	static int columns(final float widthDp) {
		final int fit = (int) Math.floor((widthDp - (2f * MARGIN) + GAP) / (CELL + GAP));
		return Math.max(1, fit);
	}

	/** The top of a row, measured down from the first one: the row's cells start here. */
	static float rowTopDp(final int row) {
		return row * (CELL + GAP);
	}

	/** How tall a grid of these rows is, gaps between rows included and none after the last. */
	static float rowsHeightDp(final int rows) {
		return (rows <= 0) ? 0f : ((rows * CELL) + ((rows - 1) * GAP));
	}

	/** The top of a queue row, measured down from the first one. */
	static float queueRowTopDp(final int row) {
		return row * (ROW + ROW_GAP);
	}

	/**
	 * How many rows a drag of this distance steps, whole rows only and rounded towards zero: a finger that has not
	 * travelled a row yet has not moved the list, which is what keeps a tap from nudging it.
	 */
	static int rowsForDrag(final float travelDp) {
		return (int) (travelDp / (ROW + ROW_GAP));
	}

	/** How many queue rows fit in a column of this height: whole rows only, and never fewer than one. */
	static int queueRowsThatFit(final float heightDp) {
		final int fit = (int) Math.floor((heightDp + ROW_GAP) / (ROW + ROW_GAP));
		return Math.max(1, fit);
	}

	/**
	 * The first row of a page, kept so that a page always shows whole rows and the last page is not a page of nothing:
	 * a plan of twenty-four tickets pages seven at a time and the last page starts at row seventeen, not at twenty-one.
	 */
	static int clampFirstRow(final int firstRow, final int rows, final int fit) {
		final int furthest = Math.max(0, rows - fit);
		return Math.min(Math.max(0, firstRow), furthest);
	}

	/** A scroll kept between the top of the content and its last screenful, so a page can never scroll into nothing. */
	static float clampScroll(final float scrollDp, final float contentDp, final float bodyDp) {
		final float furthest = Math.max(0f, contentDp - bodyDp);
		return Math.min(Math.max(0f, scrollDp), furthest);
	}

	/**
	 * The centre of one of the two round buttons, in dp above the interface's bottom edge: index 0 is the lower one.
	 *
	 * @param trayTopDp the highest point the hero tray draws at, which is the floor the pair has to clear
	 */
	static float buttonCentreDp(final int index, final float trayTopDp, final float radius) {
		return trayTopDp + BUTTON_AIR + radius + (index * ((2f * radius) + BUTTON_GAP));
	}

	/**
	 * Every number the sheet is drawn and hit-tested with, in dp, computed once from the screen it has to fit.
	 * <p>
	 * This is the sketch's geometry as data. The panel cannot draw a row at one height and hit-test it at another,
	 * because there is only one of these; a test can hold it against the sketch's numbers without a phone, and the
	 * panel logs it so the two can be compared on a device.
	 */
	record Sheet(float width, float height, float panelLeft, float panelRight, float panelBottom, float panelTop,
			float headerBottom, float bodyTop, float bodyBottom, float bodyLeft, float bodyRight, float queueRight,
			float gridLeft, float gridWidth, int columns, float rowsTop, float tallyTop, float rowsBottom, int rowsFit,
			float pauseLeft, float barLeft) {

		static final float INSET = 4f;
		static final float TOP_RESERVE = 26f;
		static final float HEADER = 30f;
		static final float MARGIN = 8f;
		static final float QUEUE_GAP = 8f;
		static final float LABEL = 14f;
		static final float TALLY = 26f;
		static final float SECTION_GAP = 6f;
		static final float INFO = 26f;
		static final float TAB_WIDTH = 62f;
		static final float TAB_GAP = 4f;
		static final float CHIP_HEIGHT = 18f;
		static final float CHIP_BOTTOM = 6f;
		/** A chip's words, measured down from its top: a bitmap font is drawn downward from the y it is given. */
		static final float CHIP_TEXT = 14f;
		static final float HEADER_GAP = 6f;
		static final float PAUSE_CHIP = 72f;
		static final float FOOD_BAR = 52f;
		static final float FOOD_BAR_HEIGHT = 5f;
		static final float FOOD_TEXT = 78f;
		/** Inside a queue row: the number, the icon, the words that start after it, and the x at its right end. */
		static final float ROW_ICON = 23f;
		static final float ROW_NUMBER = 20f;
		static final float ROW_TEXT = 6f;
		static final float ROW_REMOVE = 34f;
		static final float ROW_EDGE = 2f;

		/** The sheet on a screen of this size: the whole screen less a margin, the resource bar left visible. */
		static Sheet of(final float screenWidthDp, final float screenHeightDp) {
			final float panelLeft = INSET;
			final float panelRight = screenWidthDp - INSET;
			final float panelBottom = INSET;
			final float panelTop = screenHeightDp - TOP_RESERVE;
			final float headerBottom = panelTop - HEADER;
			final float bodyTop = headerBottom - 2f;
			final float bodyBottom = panelBottom + INFO;
			final float bodyLeft = panelLeft + MARGIN;
			final float bodyRight = panelRight - MARGIN;
			final float queueRight = bodyLeft + QUEUE_WIDTH;
			final float gridLeft = queueRight + QUEUE_GAP;
			final float gridWidth = bodyRight - gridLeft;
			final float rowsTop = bodyTop - LABEL;
			final float tallyTop = bodyBottom + 2f;
			final float rowsBottom = tallyTop + TALLY + 2f;
			final float pauseLeft = bodyRight - CHIP_HEIGHT - HEADER_GAP - PAUSE_CHIP;
			return new Sheet(screenWidthDp, screenHeightDp, panelLeft, panelRight, panelBottom, panelTop, headerBottom,
					bodyTop, bodyBottom, bodyLeft, bodyRight, queueRight, gridLeft, gridWidth,
					MacroLayout.columns(gridWidth), rowsTop, tallyTop, rowsBottom,
					MacroLayout.queueRowsThatFit(rowsTop - rowsBottom), pauseLeft, pauseLeft - HEADER_GAP - FOOD_BAR);
		}

		float tabLeftBuild() {
			return bodyLeft;
		}

		float tabLeftUnits() {
			return bodyLeft + TAB_WIDTH + TAB_GAP;
		}

		float tabBottom() {
			return headerBottom + CHIP_BOTTOM;
		}

		float closeLeft() {
			return bodyRight - CHIP_HEIGHT;
		}

		float barTop() {
			return tabBottom() + ((CHIP_HEIGHT - FOOD_BAR_HEIGHT) / 2f);
		}

		float foodTextRight() {
			return barLeft - HEADER_GAP;
		}

		float footerY() {
			return panelBottom + INFO - 3f;
		}

		/** The queue's pager: down (the later page) at the queue's right end, up just left of it. */
		float queuePagerLeft(final boolean down) {
			return queueRight - PAGER - (down ? 0f : (PAGER + 4f));
		}

		/** The grid's pager, in the footer band at the panel's right edge. */
		float gridPagerLeft(final boolean down) {
			return bodyRight - PAGER - (down ? 0f : (PAGER + 4f));
		}

		float queuePagerBottom() {
			return tallyTop;
		}

		float gridPagerBottom() {
			return panelBottom + 1f;
		}

		/** Where a range's text ends: butted against the first chip of its pager. */
		float queueRangeRight() {
			return queuePagerLeft(false) - 4f;
		}

		float gridRangeRight() {
			return gridPagerLeft(false) - 4f;
		}

		/** The width a row's name and state have before the x: what is left of the row after number, icon and x. */
		float rowTextWidth() {
			return QUEUE_WIDTH - ROW_NUMBER - 4f - ROW_ICON - ROW_TEXT - ROW_REMOVE - 4f;
		}
	}
}
