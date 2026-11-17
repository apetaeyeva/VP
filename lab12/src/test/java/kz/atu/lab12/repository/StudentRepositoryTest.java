package kz.atu.lab12.repository;

import kz.atu.lab12.model.Student;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StudentRepositoryTest {

    private StudentRepository repo;
    private Path dbFile;

    @BeforeEach
    void setUp(@TempDir Path dir) throws SQLException {
        dbFile = dir.resolve("test.db");
        repo = new StudentRepository("jdbc:sqlite:" + dbFile);
        repo.initializeDatabase();
    }

    @Test
    void firstRunCreatesEmptyTable() throws SQLException {
        assertTrue(repo.findAll().isEmpty());
    }

    @Test
    void insertAndRead() throws SQLException {
        repo.insert("Иванов Иван", "ИС-31", 3.5);
        List<Student> all = repo.findAll();
        assertEquals(1, all.size());
        assertEquals("Иванов Иван", all.get(0).fullName());
        assertEquals("ИС-31", all.get(0).groupName());
        assertEquals(3.5, all.get(0).gpa());
    }

    @Test
    void updateChangesRecord() throws SQLException {
        repo.insert("Иванов Иван", "ИС-31", 3.5);
        int id = repo.findAll().get(0).id();
        assertEquals(1, repo.update(id, "Петров Пётр", "ИС-32", 4.0));
        Student s = repo.findAll().get(0);
        assertEquals("Петров Пётр", s.fullName());
        assertEquals("ИС-32", s.groupName());
        assertEquals(4.0, s.gpa());
    }

    @Test
    void updateMissingIdReturnsZero() throws SQLException {
        assertEquals(0, repo.update(999, "X", "Y", 1.0));
    }

    @Test
    void deleteRemovesRecord() throws SQLException {
        repo.insert("Иванов Иван", "ИС-31", 3.5);
        int id = repo.findAll().get(0).id();
        assertEquals(1, repo.delete(id));
        assertTrue(repo.findAll().isEmpty());
        assertEquals(0, repo.delete(id));
    }

    @Test
    void checkConstraintRejectsGpaAboveFour() {
        assertThrows(SQLException.class, () -> repo.insert("A", "B", 5.0));
    }

    @Test
    void sqlInjectionStringIsStoredAsData() throws SQLException {
        String evil = "x'); DROP TABLE students; --";
        repo.insert(evil, "ИС-31", 2.0);
        assertEquals(evil, repo.findAll().get(0).fullName());
    }

    @Test
    void dataSurvivesReconnect() throws SQLException {
        repo.insert("Иванов Иван", "ИС-31", 3.5);
        StudentRepository again = new StudentRepository("jdbc:sqlite:" + dbFile);
        again.initializeDatabase();
        assertEquals(1, again.findAll().size());
    }

    @Test
    void unavailableDbFileThrows() {
        StudentRepository bad = new StudentRepository("jdbc:sqlite:/nonexistent_dir_xyz/students.db");
        assertThrows(SQLException.class, bad::initializeDatabase);
    }
}
