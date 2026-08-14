package ru.yandex.practicum.filmorate.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Genre;
import ru.yandex.practicum.filmorate.model.User;
import ru.yandex.practicum.filmorate.storage.FilmStorage;
import ru.yandex.practicum.filmorate.storage.GenreStorage;
import ru.yandex.practicum.filmorate.storage.MpaStorage;
import ru.yandex.practicum.filmorate.storage.UserStorage;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
public class FilmService {

    private final FilmStorage filmStorage;
    private final UserStorage userStorage;
    private final MpaStorage mpaStorage;
    private final GenreStorage genreStorage;

    @Autowired
    public FilmService(@Qualifier("filmDbStorage") FilmStorage filmStorage,
                       @Qualifier("userDbStorage") UserStorage userStorage,
                       MpaStorage mpaStorage,
                       GenreStorage genreStorage) {
        this.filmStorage = filmStorage;
        this.userStorage = userStorage;
        this.mpaStorage = mpaStorage;
        this.genreStorage = genreStorage;
    }

    public Collection<Film> findAll() {
        log.info("Запрос на получение списка всех фильмов получен");
        return filmStorage.findAll();
    }

    public Film findById(int id) {
        log.info("Запрос на получение фильма с id = {}", id);
        return getFilmOrThrow(id);
    }

    public Film create(Film film) {
        filmValidation(film);
        Film created = filmStorage.create(film);
        log.info("Фильм с id = {} успешно добавлен", created.getId());
        return created;
    }

    public Film update(Film newFilm) {
        getFilmOrThrow(newFilm.getId());

        filmValidation(newFilm);
        Film updated = filmStorage.update(newFilm);
        log.info("Фильм с id = {} успешно обновлен", updated.getId());
        return updated;
    }

    public void delete(int id) {
        getFilmOrThrow(id);

        filmStorage.delete(id);
        log.info("Фильм с id = {} успешно удалён", id);
    }

    public void addLike(int filmId, int userId) {
        getFilmOrThrow(filmId);
        getUserOrThrow(userId);
        filmStorage.addLike(filmId, userId);
        log.info("Пользователь с id = {} поставил лайк фильму с id = {}", userId, filmId);
    }

    public void removeLike(int filmId, int userId) {
        getFilmOrThrow(filmId);
        getUserOrThrow(userId);
        filmStorage.removeLike(filmId, userId);
        log.info("Пользователь с id = {} удалил лайк с фильма с id = {}", userId, filmId);
    }

    public List<Film> getPopularFilms(int count) {
        if (count <= 0) {
            log.warn("Параметр count должен быть больше нуля, передано: {}", count);
            throw new ValidationException("Количество фильмов должно быть больше нуля");
        }
        log.info("Запрос на получение {} самых популярных фильмов", count);
        return filmStorage.getPopularFilms(count);
    }

    private Film getFilmOrThrow(int filmId) {
        return filmStorage.findById(filmId)
                .orElseThrow(() -> new NotFoundException("Фильм с id = " + filmId + " не найден"));
    }

    private User getUserOrThrow(int userId) {
        return userStorage.findById(userId)
                .orElseThrow(() -> new NotFoundException("Пользователь с id = " + userId + " не найден"));
    }

    private void filmValidation(Film film) {
        if (film.getName() == null || film.getName().isBlank()) {
            log.warn("Фильм должен иметь название");
            throw new ValidationException("Название не может быть пустым");
        }
        if (film.getDescription() != null && film.getDescription().length() > 200) {
            log.warn("Вы превысили максимальную длину описания: 200 символов");
            throw new ValidationException("Максимальная длина описания — 200 символов");
        }
        if (film.getReleaseDate() == null) {
            log.warn("Дата выхода фильма не может быть пустой");
            throw new ValidationException("Дата выхода фильма не может быть пустой");
        }
        if (film.getReleaseDate().isBefore(LocalDate.of(1895, 12, 28))) {
            log.warn("Дата выпуска фильма должна быть не раньше 28/12/1895");
            throw new ValidationException("Дата релиза не может быть раньше 28 декабря 1895 года");
        }
        if (film.getDuration() <= 0) {
            log.warn("Продолжительность фильма должна быть положительным числом");
            throw new ValidationException("Продолжительность фильма должна быть положительным числом");
        }
        if (film.getMpa() == null) {
            log.warn("Рейтинг фильма не может быть пустым");
            throw new NotFoundException("Рейтинг фильма должен быть указан");
        }
        mpaStorage.findById(film.getMpa().getId())
                .orElseThrow(() -> new NotFoundException("Рейтинг с id = " + film.getMpa().getId() + " не найден"));

        if (film.getGenres() != null && !film.getGenres().isEmpty()) {
            List<Integer> genreIds = film.getGenres().stream()
                    .map(Genre::getId)
                    .distinct()
                    .collect(Collectors.toList());
            List<Genre> foundGenres = genreStorage.findAllByIds(genreIds);
            if (foundGenres.size() < genreIds.size()) {
                log.warn("Один или несколько переданных жанров не найдены");
                throw new NotFoundException("Один или несколько жанров не найдены");
            }
        }
    }
}