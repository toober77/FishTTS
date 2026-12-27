package com.toober77.fishtts;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public class HistoryRepositoryTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private MemoryStore store;
    private HistoryRepository repo;

    @Before
    public void setUp() {
        store = new MemoryStore();
        repo = new HistoryRepository(store, tmp.getRoot());
    }

    @Test
    public void fileNamesAreUniqueAndWellFormed() throws Exception {
        Pattern p = Pattern.compile("\\d{8}-\\d{6}-\\d{3}-[0-9a-z]{4}\\.mp3");
        Set<String> names = new HashSet<>();
        long now = 1_800_000_000_000L; // 同一毫秒內產生多個檔名也不能重複
        repo.dir().mkdirs();
        for (int i = 0; i < 500; i++) {
            String name = repo.newFileName(now);
            assertTrue(name, p.matcher(name).matches());
            assertTrue("duplicate " + name, names.add(name));
            assertTrue(repo.fileFor(name).createNewFile());
        }
    }

    @Test
    public void savedItemsAreNewestFirstAndAudioIsWritten() throws Exception {
        HistoryItem a = repo.save(new byte[]{1, 2, 3}, "第一句", "聲音A");
        HistoryItem b = repo.save(new byte[]{4, 5}, "第二句", "聲音B");
        List<HistoryItem> items = repo.list();
        assertEquals(2, items.size());
        assertEquals(b.fileName, items.get(0).fileName);
        assertEquals(a.fileName, items.get(1).fileName);
        assertEquals("第二句", items.get(0).text);
        assertEquals(3, repo.fileFor(a.fileName).length());
        assertFalse(a.fileName.equals(b.fileName));
    }

    @Test
    public void capKeeps200AndDeletesEvictedFiles() throws Exception {
        HistoryItem first = null;
        for (int i = 0; i < HistoryRepository.MAX_ITEMS; i++) {
            HistoryItem it = repo.save(new byte[]{1}, "第" + i + "句", "聲音");
            if (i == 0) first = it;
        }
        assertEquals(200, repo.list().size());
        assertTrue(repo.fileFor(first.fileName).exists());

        repo.save(new byte[]{1}, "第201句", "聲音");
        List<HistoryItem> items = repo.list();
        assertEquals(200, items.size());
        assertEquals("第201句", items.get(0).text);
        assertFalse("被擠掉的音檔應從磁碟刪除", repo.fileFor(first.fileName).exists());

        File[] files = repo.dir().listFiles();
        assertEquals("不應留下孤兒音檔", 200, files.length);
    }

    @Test
    public void deleteRemovesEntryAndFile() throws Exception {
        HistoryItem a = repo.save(new byte[]{1}, "a", "v");
        HistoryItem b = repo.save(new byte[]{1}, "b", "v");
        assertTrue(repo.delete(a.fileName));
        assertFalse(repo.fileFor(a.fileName).exists());
        assertEquals(1, repo.list().size());
        assertEquals(b.fileName, repo.list().get(0).fileName);
    }

    @Test
    public void durationFormatting() {
        assertEquals("0:00", HistoryRepository.formatDuration(0));
        assertEquals("0:05", HistoryRepository.formatDuration(5_000));
        assertEquals("0:05", HistoryRepository.formatDuration(5_400));
        assertEquals("1:15", HistoryRepository.formatDuration(75_000));
        assertEquals("10:02", HistoryRepository.formatDuration(602_000));
    }
}
