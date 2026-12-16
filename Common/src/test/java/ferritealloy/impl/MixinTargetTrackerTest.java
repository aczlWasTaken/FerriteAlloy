package ferritealloy.impl;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class MixinTargetTrackerTest {
    @Test
    public void singleTargetIsDoneAtOnce() {
        MixinTargetTracker<String> tracker = new MixinTargetTracker<>();
        assertTrue(tracker.transformed("m", List.of("a.A"), "a.A"));
        assertEquals(1, tracker.finished());
        assertEquals(0, tracker.pending());
    }

    @Test
    public void severalTargetsAreDoneWithTheLastOne() {
        MixinTargetTracker<String> tracker = new MixinTargetTracker<>();
        List<String> targets = List.of("a.A", "a.B", "a.C");
        assertFalse(tracker.transformed("m", targets, "a.B"));
        assertFalse(tracker.transformed("m", targets, "a.B"));
        assertFalse(tracker.transformed("m", targets, "a.A"));
        assertEquals(1, tracker.pending());
        assertTrue(tracker.transformed("m", targets, "a.C"));
        assertFalse(tracker.transformed("m", targets, "a.C"));
        assertEquals(0, tracker.pending());
    }

    @Test
    public void aTargetThatNeverLoadsKeepsTheMixin() {
        MixinTargetTracker<String> tracker = new MixinTargetTracker<>();
        List<String> targets = List.of("a.A", "pseudo.Never");
        assertFalse(tracker.transformed("m", targets, "a.A"));
        assertEquals(1, tracker.pending());
        assertEquals(0, tracker.finished());
    }

    @Test
    public void mixinsAreTrackedSeparately() {
        MixinTargetTracker<String> tracker = new MixinTargetTracker<>();
        assertTrue(tracker.transformed("m1", List.of("a.A"), "a.A"));
        assertFalse(tracker.transformed("m2", List.of("a.A", "a.B"), "a.A"));
        assertTrue(tracker.transformed("m2", List.of("a.A", "a.B"), "a.B"));
    }

    @Test
    public void slashAndDotNamesAreTheSame() {
        MixinTargetTracker<String> tracker = new MixinTargetTracker<>();
        assertTrue(tracker.transformed("m", List.of("a/b/A"), "a.b.A"));
    }

    @Test
    public void aMixinWithoutTargetsOrWithAnUnknownOneIsNeverDone() {
        MixinTargetTracker<String> tracker = new MixinTargetTracker<>();
        assertFalse(tracker.transformed("none", List.of(), "a.A"));
        assertFalse(tracker.transformed("other", List.of("x.X"), "a.A"));
        assertEquals(0, tracker.finished());
    }
}
