package com.toober77.fishtts;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

public class VoiceRepositoryTest {
    private static final String ID_A = "ebfc2bf5a84747bab0bfcba1a6c63f79";
    private static final String ID_B = "3a0c8c291cbd407da04b320581e635b9";

    private VoiceRepository repo;

    @Before
    public void setUp() {
        repo = new VoiceRepository(new MemoryStore());
    }

    @Test
    public void addAndList() {
        assertNull(repo.add("小美", ID_A));
        assertNull(repo.add(" 小明 ", " " + ID_B + " "));
        assertEquals(2, repo.list().size());
        assertEquals("小明", repo.list().get(1).name);
        assertEquals(ID_B, repo.list().get(1).id);
    }

    @Test
    public void duplicateIdOrNameRejected() {
        assertNull(repo.add("小美", ID_A));
        assertNotNull(repo.add("另一個名字", ID_A));
        assertNotNull(repo.add("另一個名字", ID_A.toUpperCase()));
        assertNotNull(repo.add("小美", ID_B));
        assertEquals(1, repo.list().size());
    }

    @Test
    public void idValidation() {
        assertNull(VoiceRepository.validate("名字", ID_A));
        assertNotNull(VoiceRepository.validate("", ID_A));
        assertNotNull(VoiceRepository.validate("名字", ""));
        assertNotNull(VoiceRepository.validate("名字", "   "));
        assertNotNull(VoiceRepository.validate("名字", "abc123"));
        assertNotNull(VoiceRepository.validate("名字", ID_A + "0"));
        assertNotNull(VoiceRepository.validate("名字", "ebfc2bf5a84747bab0bfcba1a6c63f7-"));
        assertNotNull(repo.add("名字", "xyz"));
        assertTrue(repo.list().isEmpty());
    }

    @Test
    public void deletingActiveVoiceClearsSelection() {
        repo.add("小美", ID_A);
        repo.add("小明", ID_B);
        repo.select(new VoiceItem("小美", ID_A));
        assertEquals(ID_A, repo.currentId());

        assertTrue(repo.delete(ID_B)); // 刪非使用中的聲音，不影響選用
        assertEquals(ID_A, repo.currentId());

        assertTrue(repo.delete(ID_A));
        assertEquals("", repo.currentId());
        assertEquals("", repo.currentName());
        assertTrue(repo.list().isEmpty());
        assertFalse(repo.delete(ID_A));
    }
}
