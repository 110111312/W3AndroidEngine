package com.etheller.warsmash.viewer5.handlers.w3x.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.etheller.warsmash.util.War3ID;
import com.etheller.warsmash.viewer5.handlers.w3x.simulation.macro.MacroTicket;
import com.etheller.warsmash.viewer5.handlers.w3x.simulation.macro.TicketState;

/**
 * The queue is the plan, not the executor's last word about it.
 * <p>
 * The bug this holds down: the queue was built from {@code executor.getStates()}, so a ticket that had just been removed
 * stayed on the sheet until the next pass published new states -- you removed a row and it was still there, which is how
 * it was reported. The states are published on a beat; the plan is edited immediately; drawing from the slower of the
 * two means the sheet lies for as long as the beat is.
 */
class MacroPlanStatesTest {
	private static MacroTicket ticket(final String code) {
		return MacroTicket.research(War3ID.fromString(code));
	}

	@Test
	void aRemovedTicketIsNotInTheQueueEvenWhileItsStateIsStillPublished() {
		final MacroTicket first = ticket("Resm");
		final MacroTicket second = ticket("Resw");
		final MacroTicket removed = ticket("Resz");
		// the executor has not published again yet: it still speaks for a ticket the plan no longer holds
		final List<TicketState> stale = Arrays.asList(TicketState.ready(0, first), TicketState.ready(1, second),
				TicketState.ready(2, removed));
		final List<TicketState> drawn = MacroPanel.planStates(Arrays.asList(first, second), stale);
		assertEquals(2, drawn.size(), "the removed ticket is drawn again");
		assertSame(first, drawn.get(0).getTicket());
		assertSame(second, drawn.get(1).getTicket());
	}

	@Test
	void aTicketAddedSinceTheLastPassIsDrawnRatherThanMissing() {
		final MacroTicket old = ticket("Resm");
		final MacroTicket added = ticket("Resw");
		// the plan has the new ticket, the executor has not seen it yet
		final List<TicketState> drawn = MacroPanel.planStates(Arrays.asList(old, added),
				Collections.singletonList(TicketState.ready(0, old)));
		assertEquals(2, drawn.size(), "a ticket added a moment ago is missing from the sheet");
		assertSame(added, drawn.get(1).getTicket());
		assertTrue(drawn.get(1).isAffordable(), "with no state yet, a ticket is waiting for nothing");
	}

	@Test
	void theQueueFollowsThePlansOrderAfterATicketMoves() {
		final MacroTicket first = ticket("Resm");
		final MacroTicket second = ticket("Resw");
		// the plan now runs second, first; the states are still in the old order
		final List<TicketState> drawn = MacroPanel.planStates(Arrays.asList(second, first),
				Arrays.asList(TicketState.ready(0, first), TicketState.ready(1, second)));
		assertSame(second, drawn.get(0).getTicket(), "the queue kept the order the states were published in");
		assertSame(first, drawn.get(1).getTicket());
	}

	@Test
	void everyTicketAppearsExactlyOnce() {
		final List<MacroTicket> plan = new ArrayList<>();
		final List<TicketState> states = new ArrayList<>();
		for (int i = 0; i < 9; i++) {
			final MacroTicket one = ticket("R0" + i);
			plan.add(one);
			if ((i % 2) == 0) {
				states.add(TicketState.ready(i, one));
			}
		}
		final List<TicketState> drawn = MacroPanel.planStates(plan, states);
		assertEquals(plan.size(), drawn.size());
		for (int i = 0; i < plan.size(); i++) {
			assertSame(plan.get(i), drawn.get(i).getTicket(), "ticket " + i + " is out of place");
		}
	}
}
