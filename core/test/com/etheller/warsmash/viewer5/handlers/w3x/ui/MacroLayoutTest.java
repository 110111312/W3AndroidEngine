package com.etheller.warsmash.viewer5.handlers.w3x.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * The macro sheet's arithmetic: how many icons fit across it, how tall its rows are, and where its scroll stops. The
 * panel draws and hit-tests with these numbers, so a mistake here is a cell nobody can tap -- which is exactly the kind
 * of bug a screenshot cannot show.
 */
class MacroLayoutTest {
	@Test
	void theColumnRightOfTheQueueHoldsEightIcons() {
		// The sheet as this phone shows it: 760dp less its margins and the queue down the left.
		assertEquals(8, MacroLayout.columns(448f));
	}

	@Test
	void aNarrowSheetStillHoldsOneIconAndNeverNone() {
		assertEquals(1, MacroLayout.columns(52f));
		assertEquals(1, MacroLayout.columns(0f));
	}

	@Test
	void rowsStackByTheirOwnHeightPlusTheGap() {
		assertEquals(0f, MacroLayout.rowTopDp(0), 0.001f);
		assertEquals(MacroLayout.CELL + MacroLayout.GAP, MacroLayout.rowTopDp(1), 0.001f);
		assertEquals(0f, MacroLayout.rowsHeightDp(0), 0.001f);
		// Two rows are two cells and the gap between them, not three.
		assertEquals((2f * MacroLayout.CELL) + MacroLayout.GAP, MacroLayout.rowsHeightDp(2), 0.001f);
	}

	@Test
	void theScrollStopsAtTheTopAndAtTheEnd() {
		assertEquals(0f, MacroLayout.clampScroll(-40f, 300f, 120f), 0.001f);
		assertEquals(180f, MacroLayout.clampScroll(500f, 300f, 120f), 0.001f);
	}

	@Test
	void contentThatFitsDoesNotScrollAtAll() {
		assertEquals(0f, MacroLayout.clampScroll(60f, 100f, 120f), 0.001f);
	}

	@Test
	void theQueueColumnHoldsSevenRowsBetweenTheHeaderAndTheFooter() {
		// 302dp of body, less the label, the sum line and their gaps: the sketch's own seven rows at 30dp.
		assertEquals(7, MacroLayout.queueRowsThatFit(250f));
		assertEquals(1, MacroLayout.queueRowsThatFit(0f));
		assertEquals(MacroLayout.ROW + MacroLayout.ROW_GAP, MacroLayout.queueRowTopDp(1), 0.001f);
	}

	@Test
	void aShortLastPageIsStillAPageOfWholeRows() {
		// 24 tickets, seven to a page: the last page starts at 17 and ends exactly on the last one.
		assertEquals(17, MacroLayout.clampFirstRow(21, 24, 7));
		assertEquals(0, MacroLayout.clampFirstRow(-3, 24, 7));
		assertEquals(0, MacroLayout.clampFirstRow(4, 5, 7));
	}
}
