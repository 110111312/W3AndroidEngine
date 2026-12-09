package com.etheller.warsmash.viewer5.handlers.w3x.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * What a drag does to a list, without a phone.
 * <p>
 * Both lists are longer than the columns they are drawn in, and the report was "the list is still not scrollable", so
 * the arithmetic of a drag is pinned here: a finger that has not travelled a whole row must not move the queue (or a tap
 * would nudge it), and one that has must move it by exactly the rows it travelled, never past the first or the last.
 */
class MacroScrollTest {
	/** The queue's step: one row and the gap under it. */
	private static final float STEP = MacroLayout.ROW + MacroLayout.ROW_GAP;

	@Test
	void aFingerThatHasNotTravelledARowHasNotMovedTheList() {
		assertEquals(0, MacroLayout.rowsForDrag(0f));
		assertEquals(0, MacroLayout.rowsForDrag(STEP - 0.01f));
		// a tap wobbles a little; a wobble is not a scroll
		assertEquals(0, MacroLayout.rowsForDrag(-(STEP - 0.01f)));
	}

	@Test
	void oneRowIsOneRowWhateverTheStepsAreDoneIn() {
		assertEquals(1, MacroLayout.rowsForDrag(STEP));
		assertEquals(3, MacroLayout.rowsForDrag(3f * STEP));
		assertEquals(-2, MacroLayout.rowsForDrag(-2f * STEP));
		// a long swipe is the whole of it, not its remainder
		assertEquals(10, MacroLayout.rowsForDrag((10.9f * STEP)));
	}

	@Test
	void theFirstPageNeverStartsAboveTheFirstTicket() {
		assertEquals(0, MacroLayout.clampFirstRow(-5, 22, 7));
	}

	@Test
	void theLastPageIsAPageOfRowsRatherThanAPageOfNothing() {
		// 22 tickets, seven rows: the furthest first row is 15, so the last page shows 16 to 22
		assertEquals(15, MacroLayout.clampFirstRow(20, 22, 7));
		assertEquals(15, MacroLayout.clampFirstRow(15, 22, 7));
	}

	@Test
	void aPlanShorterThanTheColumnNeverScrolls() {
		assertEquals(0, MacroLayout.clampFirstRow(3, 5, 7));
	}

	@Test
	void theIconsStopAtTheirOwnEdges() {
		final float body = 200f;
		final float content = 520f;
		assertEquals(0f, MacroLayout.clampScroll(-40f, content, body));
		assertEquals(content - body, MacroLayout.clampScroll(4000f, content, body));
		assertEquals(120f, MacroLayout.clampScroll(120f, content, body));
	}
}
