package ru.yandex.practicum.filmorate.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import ru.yandex.practicum.filmorate.dal.GenreDbStorage;
import ru.yandex.practicum.filmorate.dal.MpaDbStorage;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Mpa;
import ru.yandex.practicum.filmorate.service.FilmService;
import ru.yandex.practicum.filmorate.storage.FilmStorage;
import ru.yandex.practicum.filmorate.storage.InMemoryFilmStorage;
import ru.yandex.practicum.filmorate.storage.InMemoryUserStorage;
import ru.yandex.practicum.filmorate.storage.UserStorage;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class FilmControllerTest {

    private FilmController filmController;

    @BeforeEach
    void setUp() {
        FilmStorage filmStorage = new InMemoryFilmStorage();
        UserStorage userStorage = new InMemoryUserStorage();
        MpaDbStorage mpaDbStorage = Mockito.mock(MpaDbStorage.class);
        GenreDbStorage genreDbStorage = Mockito.mock(GenreDbStorage.class);

        Mpa mpa = new Mpa();
        mpa.setId(1);
        mpa.setName("G");
        Mockito.when(mpaDbStorage.findById(1)).thenReturn(Optional.of(mpa));

        FilmService filmService = new FilmService(filmStorage, userStorage, mpaDbStorage, genreDbStorage);
        filmController = new FilmController(filmService);
    }

    private Film makeValidFilmWithMpa() {
        Film film = new Film();
        Mpa mpa = new Mpa();
        mpa.setId(1);
        film.setMpa(mpa);
        return film;
    }

    @Test
    void shouldThrowExceptionWhenNameIsBlank() {
        Film film = makeValidFilmWithMpa();
        film.setName("");
        film.setDescription("Описание");
        film.setReleaseDate(LocalDate.of(2000, 1, 1));
        film.setDuration(120);

        assertThrows(ValidationException.class, () -> filmController.create(film));
    }

    @Test
    void shouldPassIfEverythingCorrect() {
        Film film = makeValidFilmWithMpa();
        film.setName("Дьявол носит Prada");
        film.setDescription("Начинающая журналистка Энди устраивается младшей помощницей к Миранде Пристли");
        film.setReleaseDate(LocalDate.of(2006, 6, 22));
        film.setDuration(109);

        assertDoesNotThrow(() -> filmController.create(film));
    }

    @Test
    void shouldThrowExceptionWhenDescriptionTooLong() {
        Film film = makeValidFilmWithMpa();
        film.setName("Название");
        film.setDescription("а".repeat(201));
        film.setReleaseDate(LocalDate.of(2000, 1, 1));
        film.setDuration(120);

        assertThrows(ValidationException.class, () -> filmController.create(film));
    }

    @Test
    void shouldPassWhenDescriptionIsExactly200() {
        Film film = makeValidFilmWithMpa();
        film.setName("Название");
        film.setDescription("а".repeat(200));
        film.setReleaseDate(LocalDate.of(2000, 1, 1));
        film.setDuration(120);

        assertDoesNotThrow(() -> filmController.create(film));
    }

    @Test
    void shouldThrowExceptionWhenReleaseDateTooEarly() {
        Film film = makeValidFilmWithMpa();
        film.setName("Название");
        film.setDescription("Описание");
        film.setReleaseDate(LocalDate.of(1895, 12, 27)); // на день раньше границы
        film.setDuration(120);

        assertThrows(ValidationException.class, () -> filmController.create(film));
    }

    @Test
    void shouldPassWhenReleaseDateIRightOnTheEdge() {
        Film film = makeValidFilmWithMpa();
        film.setName("Название");
        film.setDescription("Описание");
        film.setReleaseDate(LocalDate.of(1895, 12, 28));
        film.setDuration(120);

        assertDoesNotThrow(() -> filmController.create(film));
    }

    @Test
    void shouldThrowExceptionWhenDurationIsZero() {
        Film film = makeValidFilmWithMpa();
        film.setName("Название");
        film.setDescription("Описание");
        film.setReleaseDate(LocalDate.of(2000, 1, 1));
        film.setDuration(0);

        assertThrows(ValidationException.class, () -> filmController.create(film));
    }

    @Test
    void shouldThrowExceptionWhenDurationIsNegative() {
        Film film = makeValidFilmWithMpa();
        film.setName("Название");
        film.setDescription("Описание");
        film.setReleaseDate(LocalDate.of(2000, 1, 1));
        film.setDuration(-10);

        assertThrows(ValidationException.class, () -> filmController.create(film));
    }
}
