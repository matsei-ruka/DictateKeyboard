package dev.patrickgold.florisboard.dictate.ptt

import dev.patrickgold.florisboard.dictate.ptt.HardwarePttStateMachine.Command
import dev.patrickgold.florisboard.dictate.ptt.HardwarePttStateMachine.Event
import dev.patrickgold.florisboard.dictate.ptt.HardwarePttStateMachine.Phase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HardwarePttStateMachineTest {
    @Test
    fun holdOfAtLeast400MsStopsAndTranscribesOnRelease() {
        val m = HardwarePttStateMachine()
        assertEquals(Command.START, m.onDown(1_000, Phase.IDLE))
        assertEquals(Command.STOP_AND_TRANSCRIBE, m.onUp(1_400, Phase.RECORDING))
    }

    @Test
    fun holdWorksEvenWhenTheRecordingIsStillStartingAtRelease() {
        val m = HardwarePttStateMachine()
        assertEquals(Command.START, m.onDown(0, Phase.IDLE))
        assertEquals(Command.STOP_AND_TRANSCRIBE, m.onUp(900, Phase.STARTING))
    }

    @Test
    fun quickTapKeepsRecordingAndTheNextPressStopsIt() {
        val m = HardwarePttStateMachine()
        assertEquals(Command.START, m.onDown(0, Phase.IDLE))
        assertEquals(Command.NONE, m.onUp(150, Phase.RECORDING))
        assertEquals(Command.STOP_AND_TRANSCRIBE, m.onDown(3_000, Phase.RECORDING))
        assertEquals(Command.NONE, m.onUp(3_080, Phase.BUSY))
    }

    @Test
    fun quickTapWhoseReleaseLandsBeforeTheRecorderRunsIsStillATap() {
        val m = HardwarePttStateMachine()
        assertEquals(Command.START, m.onDown(0, Phase.IDLE))
        assertEquals(Command.NONE, m.onUp(120, Phase.STARTING))
        assertEquals(Command.STOP_AND_TRANSCRIBE, m.onDown(2_000, Phase.RECORDING))
        assertEquals(Command.NONE, m.onUp(2_050, Phase.RECORDING))
    }

    @Test
    fun pressWhileTranscribingCancelsAndItsReleaseDoesNothing() {
        val m = HardwarePttStateMachine()
        assertEquals(Command.CANCEL_BUSY, m.onDown(0, Phase.BUSY))
        assertEquals(Command.NONE, m.onUp(100, Phase.IDLE))
        assertEquals(Command.START, m.onDown(1_000, Phase.IDLE))
    }

    @Test
    fun pressWhileARecordingStartedElsewhereIsRunningStopsIt() {
        val m = HardwarePttStateMachine()
        assertEquals(Command.STOP_AND_TRANSCRIBE, m.onDown(0, Phase.RECORDING))
        assertEquals(Command.NONE, m.onUp(700, Phase.BUSY))
    }

    @Test
    fun duplicateDeliveriesWithin50MsAreDroppedLaterOnesAreNot() {
        val m = HardwarePttStateMachine()
        assertFalse(m.isDuplicate(Event.DOWN, 10_000))
        assertTrue(m.isDuplicate(Event.DOWN, 10_003))
        assertFalse(m.isDuplicate(Event.UP, 10_002))
        assertTrue(m.isDuplicate(Event.UP, 10_003))
        assertFalse(m.isDuplicate(Event.DOWN, 10_500))
        assertFalse(m.isDuplicate(Event.UP, 10_700))
    }

    @Test
    fun releaseWithoutAPressDoesNothing() {
        val m = HardwarePttStateMachine()
        assertEquals(Command.NONE, m.onUp(0, Phase.RECORDING))
    }

    @Test
    fun releaseAfterAFailedStartIsForgotten() {
        val m = HardwarePttStateMachine()
        assertEquals(Command.START, m.onDown(0, Phase.IDLE))
        assertEquals(Command.NONE, m.onUp(800, Phase.IDLE))
        assertEquals(Command.START, m.onDown(2_000, Phase.IDLE))
    }
}
