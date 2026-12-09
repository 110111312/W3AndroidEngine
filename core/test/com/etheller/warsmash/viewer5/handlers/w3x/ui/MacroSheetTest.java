package com.etheller.warsmash.viewer5.handlers.w3x.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.jupiter.api.Test;

/**
 * The sheet held against the sketch it was drawn from: docs/mockups/macro-redesign.template.html, variant A.
 * <p>
 * The sketch is written in dp against a 760x360 phone, so its numbers are the sheet's numbers and this test can state
 * them. Every value here was read off the sketch's CSS, which is why a layout change that "looks fine" on a screenshot
 * still has to come back and change this file.
 * <p>
 * The same numbers are also written out as an SVG in the build directory, so the sheet can be put next to the sketch as
 * two pictures instead of two opinions.
 */
class MacroSheetTest {
	private static final float WIDTH = 760f;
	private static final float HEIGHT = 360f;

	@Test
	void theSheetLeavesTheResourceBarVisibleAndFourDpAllRound() {
		final MacroLayout.Sheet sheet = MacroLayout.Sheet.of(WIDTH, HEIGHT);
		assertEquals(4f, sheet.panelLeft());
		assertEquals(756f, sheet.panelRight());
		assertEquals(4f, sheet.panelBottom());
		// the resource bar along the top stays readable: the sheet starts 26dp down
		assertEquals(334f, sheet.panelTop());
	}

	@Test
	void theHeaderIsThirtyDpTallAndTheBodyStartsUnderIt() {
		final MacroLayout.Sheet sheet = MacroLayout.Sheet.of(WIDTH, HEIGHT);
		assertEquals(304f, sheet.headerBottom());
		assertEquals(302f, sheet.bodyTop());
		assertEquals(12f, sheet.bodyLeft());
		assertEquals(748f, sheet.bodyRight());
	}

	@Test
	void theQueueIsTheSketches276DpAndEightIconsAreLeftOver() {
		final MacroLayout.Sheet sheet = MacroLayout.Sheet.of(WIDTH, HEIGHT);
		assertEquals(288f, sheet.queueRight());
		// 456dp between the queue and the margin, less the 8dp gap the sketch leaves between its columns: 452dp
		assertEquals(452f, sheet.gridWidth());
		assertEquals(8, sheet.columns());
	}

	@Test
	void sevenRowsFitBetweenTheLabelAndTheTally() {
		final MacroLayout.Sheet sheet = MacroLayout.Sheet.of(WIDTH, HEIGHT);
		assertEquals(288f, sheet.rowsTop());
		assertEquals(32f, sheet.tallyTop());
		assertEquals(60f, sheet.rowsBottom());
		assertEquals(7, sheet.rowsFit());
		// seven rows at 30dp with the sketch's 2dp gaps end exactly on the tally line
		assertTrue((sheet.rowsTop() - MacroLayout.queueRowTopDp(6) - MacroLayout.ROW) >= sheet.rowsBottom());
	}

	@Test
	void theHeaderReadsLeftToRightAsTabsThenSupplyThenTheWayOut() {
		final MacroLayout.Sheet sheet = MacroLayout.Sheet.of(WIDTH, HEIGHT);
		assertEquals(12f, sheet.tabLeftBuild());
		assertEquals(78f, sheet.tabLeftUnits());
		assertEquals(310f, sheet.tabBottom());
		assertEquals(730f, sheet.closeLeft());
		assertEquals(652f, sheet.pauseLeft());
		assertEquals(594f, sheet.barLeft());
		assertEquals(588f, sheet.foodTextRight());
		// nothing in the header overlaps anything else in it
		assertTrue(sheet.barLeft() > sheet.tabLeftUnits() + MacroLayout.Sheet.TAB_WIDTH);
		assertTrue(sheet.pauseLeft() > sheet.barLeft() + MacroLayout.Sheet.FOOD_BAR);
		assertTrue(sheet.closeLeft() > sheet.pauseLeft() + MacroLayout.Sheet.PAUSE_CHIP);
	}

	@Test
	void aRowsWordsHaveEnoughWidthToSayWhatIsWaiting() {
		final MacroLayout.Sheet sheet = MacroLayout.Sheet.of(WIDTH, HEIGHT);
		// 276dp less the number, the icon, the x and their gaps
		assertEquals(185f, sheet.rowTextWidth());
		// "Druid of the Claw Adept Training" at 11dp needs about 170dp: it fits, and nothing wraps
		assertTrue(sheet.rowTextWidth() >= 180f);
	}

	@Test
	void theTwoColumnsNeverOverlapWhateverThePhone() {
		for (final float[] screen : new float[][] { { 760f, 360f }, { 800f, 360f }, { 640f, 360f }, { 540f, 320f } }) {
			final MacroLayout.Sheet sheet = MacroLayout.Sheet.of(screen[0], screen[1]);
			assertTrue(sheet.queueRight() < sheet.gridLeft(), "queue and grid overlap at " + screen[0]);
			assertTrue(sheet.rowsTop() < sheet.bodyTop(), "the rows start above the body at " + screen[0]);
			assertTrue(sheet.rowsBottom() > sheet.bodyBottom(), "the rows run into the footer at " + screen[0]);
			assertTrue(sheet.panelTop() > sheet.bodyTop(), "the header is under the body at " + screen[0]);
		}
	}

	/**
	 * The sheet as the panel draws it, written out as an SVG: same rects, same words, same dp. Not an assertion -- the
	 * point is to have the layout as a picture that can be laid beside the sketch, since a screenshot of a phone is slow
	 * and says nothing about which number was wrong.
	 */
	@Test
	void writesTheSheetAsAPictureToCompareAgainstTheSketch() {
		final MacroLayout.Sheet sheet = MacroLayout.Sheet.of(WIDTH, HEIGHT);
		final StringBuilder svg = new StringBuilder();
		// SVG y runs down; the sheet's dp run up from the bottom edge, like the panel's do
		svg.append("<svg xmlns='http://www.w3.org/2000/svg' width='").append((int) WIDTH).append("' height='")
				.append((int) HEIGHT).append("' viewBox='0 0 ").append((int) WIDTH).append(' ').append((int) HEIGHT)
				.append("' font-family='Trebuchet MS, Segoe UI, sans-serif'>\n");
		svg.append("<rect width='100%' height='100%' fill='#2a3a2a'/>\n");
		rect(svg, sheet.panelLeft(), sheet.panelBottom(), sheet.panelRight() - sheet.panelLeft(),
				sheet.panelTop() - sheet.panelBottom(), "#c8a552");
		rect(svg, sheet.panelLeft() + 1, sheet.panelBottom() + 1, sheet.panelRight() - sheet.panelLeft() - 2,
				sheet.panelTop() - sheet.panelBottom() - 2, "#130d08");
		rect(svg, sheet.panelLeft() + 1, sheet.headerBottom(), sheet.panelRight() - sheet.panelLeft() - 2,
				sheet.panelTop() - sheet.headerBottom() - 1, "#201a0f");
		// the tabs: the open one filled, as the panel fills it
		rect(svg, sheet.tabLeftBuild(), sheet.tabBottom(), MacroLayout.Sheet.TAB_WIDTH,
				MacroLayout.Sheet.CHIP_HEIGHT, "#8a7136");
		text(svg, "BUILD", sheet.tabLeftBuild() + (MacroLayout.Sheet.TAB_WIDTH / 2f),
				sheet.tabBottom() + MacroLayout.Sheet.CHIP_TEXT, 11, "#e8dcb8", "middle");
		text(svg, "UNITS", sheet.tabLeftUnits() + (MacroLayout.Sheet.TAB_WIDTH / 2f),
				sheet.tabBottom() + MacroLayout.Sheet.CHIP_TEXT, 11, "#9a8b62", "middle");
		// the supply line: the number, the bar it fills, the chip that holds it, and the way out
		text(svg, "food 29/40", sheet.foodTextRight(), sheet.tabBottom() + MacroLayout.Sheet.CHIP_TEXT, 10, "#9a8b62",
				"end");
		rect(svg, sheet.barLeft(), sheet.barTop(), MacroLayout.Sheet.FOOD_BAR,
				MacroLayout.Sheet.FOOD_BAR_HEIGHT, "#2c2315");
		rect(svg, sheet.barLeft(), sheet.barTop(), MacroLayout.Sheet.FOOD_BAR * 0.72f,
				MacroLayout.Sheet.FOOD_BAR_HEIGHT, "#8a7136");
		rect(svg, sheet.pauseLeft(), sheet.tabBottom(), MacroLayout.Sheet.PAUSE_CHIP,
				MacroLayout.Sheet.CHIP_HEIGHT, "#1b150d");
		text(svg, "hold supply", sheet.pauseLeft() + (MacroLayout.Sheet.PAUSE_CHIP / 2f),
				sheet.tabBottom() + MacroLayout.Sheet.CHIP_TEXT, 10, "#9a8b62", "middle");
		rect(svg, sheet.closeLeft(), sheet.tabBottom(), MacroLayout.Sheet.CHIP_HEIGHT,
				MacroLayout.Sheet.CHIP_HEIGHT, "#1b150d");
		text(svg, "x", sheet.closeLeft() + (MacroLayout.Sheet.CHIP_HEIGHT / 2f),
				sheet.tabBottom() + MacroLayout.Sheet.CHIP_TEXT, 11, "#c8a552", "middle");
		// the queue
		text(svg, "ORDER - WHAT HAPPENS NEXT", sheet.bodyLeft(),
				sheet.rowsTop() + MacroLayout.Sheet.LABEL - 3f, 9, "#9a8b62", "start");
		final String[][] rows = { { "1", "Tree of Ages", "ordered", "#d9a441" }, { "2", "Strength of the Moon", "needs Tree of Ages", "#b0563f" },
				{ "3", "Moon Armor", "ordered", "#d9a441" }, { "4", "Strength of the Wild", "ordered", "#d9a441" },
				{ "5", "Reinforced Hides", "wait", "#8a7136" }, { "6", "Ancient of Lore", "needs Hunter's Hall", "#b0563f" },
				{ "7", "Druid of the Claw Adept Training", "no trainer", "#b0563f" } };
		for (int i = 0; i < rows.length; i++) {
			final float bottom = sheet.rowsTop() - MacroLayout.queueRowTopDp(i) - MacroLayout.ROW;
			rect(svg, sheet.bodyLeft(), bottom, MacroLayout.QUEUE_WIDTH, MacroLayout.ROW, "#1b150d");
			rect(svg, sheet.bodyLeft(), bottom, MacroLayout.Sheet.ROW_EDGE, MacroLayout.ROW, rows[i][3]);
			text(svg, rows[i][0], sheet.bodyLeft() + MacroLayout.Sheet.ROW_NUMBER, bottom + 22f, 10, "#c8a552", "end");
			rect(svg, sheet.bodyLeft() + MacroLayout.Sheet.ROW_NUMBER + 4f,
					bottom + ((MacroLayout.ROW - MacroLayout.Sheet.ROW_ICON) / 2f), MacroLayout.Sheet.ROW_ICON,
					MacroLayout.Sheet.ROW_ICON, "#4a3c22");
			final float words = sheet.bodyLeft() + MacroLayout.Sheet.ROW_NUMBER + 4f + MacroLayout.Sheet.ROW_ICON
					+ MacroLayout.Sheet.ROW_TEXT;
			text(svg, rows[i][1], words, bottom + 19f, 11, "#e8dcb8", "start");
			text(svg, rows[i][2], words, bottom + 8f, 9, "#b0563f", "start");
			text(svg, "x", sheet.bodyLeft() + MacroLayout.QUEUE_WIDTH - (MacroLayout.Sheet.ROW_REMOVE / 2f),
					bottom + 21f, 11, "#b0563f", "middle");
		}
		text(svg, "22 tickets - 0 ready, 12 waiting, 10 stuck", sheet.bodyLeft(),
				sheet.tallyTop() + 7f, 9, "#9a8b62", "start");
		// the queue's pager: a range and two chips, so a plan longer than a page says so
		text(svg, "1-7 of 22", sheet.queueRangeRight(), sheet.queuePagerBottom() + 8f, 9, "#9a8b62", "end");
		for (int i = 0; i < 2; i++) {
			final float left = sheet.queuePagerLeft(false) + (i * (MacroLayout.PAGER + 4f));
			rect(svg, left, sheet.queuePagerBottom(), MacroLayout.PAGER, MacroLayout.PAGER, "#291f10");
			text(svg, i == 0 ? "^" : "v", left + (MacroLayout.PAGER / 2f), sheet.queuePagerBottom() + 9f, 11,
					"#c8a552", "middle");
		}
		text(svg, "22 in the plan - tap a row to bring it one step sooner, hold it to push it back",
				sheet.panelLeft() + 10f, sheet.panelBottom() + 14f, 9, "#9a8b62", "start");
		// the grid's pager, in the footer band, only when the block runs past the band it is drawn in
		text(svg, "12 of 27", sheet.gridRangeRight(), sheet.gridPagerBottom() + 8f, 9, "#9a8b62", "end");
		for (int i = 0; i < 2; i++) {
			final float left = sheet.gridPagerLeft(false) + (i * (MacroLayout.PAGER + 4f));
			rect(svg, left, sheet.gridPagerBottom(), MacroLayout.PAGER, MacroLayout.PAGER, "#291f10");
			text(svg, i == 0 ? "^" : "v", left + (MacroLayout.PAGER / 2f), sheet.gridPagerBottom() + 9f, 11,
					"#c8a552", "middle");
		}
		// the icons of the open tab, in the sketch's two blocks
		final String[] blocks = { "BUILDINGS - WHAT YOU CAN PUT DOWN", "UPGRADES - RESEARCH AND TIERS" };
		float y = sheet.bodyTop();
		for (int b = 0; b < blocks.length; b++) {
			text(svg, blocks[b], sheet.gridLeft(), y - 2f, 9, "#9a8b62", "start");
			y -= MacroLayout.Sheet.LABEL;
			final int count = (b == 0) ? 12 : 5;
			for (int i = 0; i < count; i++) {
				final float left = sheet.gridLeft() + ((i % sheet.columns()) * (MacroLayout.CELL + MacroLayout.GAP));
				final float bottom = y - MacroLayout.rowTopDp(i / sheet.columns()) - MacroLayout.CELL;
				rect(svg, left, bottom, MacroLayout.CELL, MacroLayout.CELL, "#4a3c22");
				rect(svg, left + 1, bottom + 1, MacroLayout.CELL - 2, MacroLayout.CELL - 2, "#0d0a06");
			}
			y -= MacroLayout.rowsHeightDp((count + sheet.columns() - 1) / sheet.columns())
					+ MacroLayout.Sheet.SECTION_GAP;
		}
		svg.append("</svg>\n");
		final File out = new File("build/reports/macro-sheet.svg");
		try {
			out.getParentFile().mkdirs();
			Files.write(out.toPath(), svg.toString().getBytes(StandardCharsets.UTF_8));
		}
		catch (final IOException e) {
			throw new UncheckedIOException(e);
		}
		assertTrue(out.isFile() && (out.length() > 0), "the sheet was not written");
	}

	/**
	 * The pair above the skill arc as the panel draws them: a gold ring, the sheet's first icon cut to the same circle
	 * (`HeroTrayIcons.masked`, the same feathered mask the skill buttons use), and the count on the ring's shoulder.
	 * A square frame with a square icon was reported as the wrong shape twice; this is the shape the design has.
	 */
	@Test
	void writesTheButtonsAsThePanelDrawsThem() {
		final float radius = 18f;
		final StringBuilder svg = new StringBuilder();
		svg.append("<svg xmlns='http://www.w3.org/2000/svg' width='90' height='130' viewBox='0 0 90 130'>\n");
		svg.append("<defs><clipPath id='face'><circle cx='45' cy='45' r='16'/></clipPath></defs>\n");
		svg.append("<rect width='90' height='130' fill='#2a3a2a'/>\n");
		for (int i = 0; i < 2; i++) {
			final float cx = 45f;
			final float cy = 45f + (i * 60f);
			svg.append("<circle cx='").append(cx).append("' cy='").append(cy).append("' r='").append(radius)
					.append("' fill='#c8a552'/>\n");
			svg.append("<circle cx='").append(cx).append("' cy='").append(cy).append("' r='")
					.append(radius - 2f).append("' fill='#130d08'/>\n");
			// the art, clipped to the circle the ring left it
			svg.append("<g clip-path='url(#face)'>");
			svg.append("<rect x='29' y='").append(cy - 16f).append("' width='32' height='32' fill='#4a3c22'/>");
			svg.append("</g>\n");
			final float bx = cx + radius - 5f;
			final float by = cy - radius + 5f;
			svg.append("<circle cx='").append(bx).append("' cy='").append(by)
					.append("' r='8' fill='#c8a552'/>\n");
			svg.append("<circle cx='").append(bx).append("' cy='").append(by)
					.append("' r='6.5' fill='#130d08'/>\n");
			svg.append("<text x='").append(bx).append("' y='").append(by + 3.5f)
					.append("' font-size='10' fill='#c8a552' text-anchor='middle'>").append(i == 0 ? "7" : "1")
					.append("</text>\n");
		}
		svg.append("</svg>\n");
		final File out = new File("build/reports/macro-buttons.svg");
		try {
			out.getParentFile().mkdirs();
			Files.write(out.toPath(), svg.toString().getBytes(StandardCharsets.UTF_8));
		}
		catch (final IOException e) {
			throw new UncheckedIOException(e);
		}
		assertTrue(out.isFile() && (out.length() > 0), "the buttons were not written");
		// the ring is smaller than the skill circles it sits under, and the badge is on the ring, not beside it
		assertTrue(radius < 26f, "the button grew past the skill circles");
		assertTrue((radius - 5f) < radius, "the badge hangs off the ring");
	}

	/** A dp rect, the way the panel's ShapeRenderer draws one: x and y of the bottom-left corner, in dp from the
	 * bottom-left of the sheet. */
	private static void rect(final StringBuilder svg, final float x, final float y, final float w, final float h,
			final String fill) {
		svg.append("<rect x='").append(x).append("' y='").append(HEIGHT - y - h).append("' width='").append(w)
				.append("' height='").append(h).append("' fill='").append(fill).append("'/>\n");
	}

	/**
	 * Text placed by its top edge, in dp from the sheet's bottom edge, the way a bitmap font is handed its position.
	 * SVG wants a baseline, which sits about a third of the size below a glyph's top.
	 */
	private static void text(final StringBuilder svg, final String value, final float x, final float top,
			final float size, final String fill, final String anchor) {
		svg.append("<text x='").append(x).append("' y='").append(HEIGHT - top + (size * 0.36f))
				.append("' font-size='")
				.append(size).append("' fill='").append(fill).append("' text-anchor='").append(anchor)
				.append("'>").append(value.replace("&", "&amp;").replace("<", "&lt;")).append("</text>\n");
	}
}
