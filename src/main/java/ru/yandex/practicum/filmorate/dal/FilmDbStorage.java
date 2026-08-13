package ru.yandex.practicum.filmorate.dal;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Component;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Genre;
import ru.yandex.practicum.filmorate.model.Mpa;
import ru.yandex.practicum.filmorate.storage.FilmStorage;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

@Component("filmDbStorage")
public class FilmDbStorage implements FilmStorage {
    private final JdbcTemplate jdbcTemplate;

    public FilmDbStorage(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Collection<Film> findAll() {
        String sql = "SELECT * FROM movies";
        List<Film> films = jdbcTemplate.query(sql, this::mapRowToFilm);
        films.forEach(this::loadGenresAndLikes);
        return films;
    }

    @Override
    public Optional<Film> findById(int id) {
        String sql = "SELECT * FROM movies WHERE movie_id = ?";
        List<Film> result = jdbcTemplate.query(sql, this::mapRowToFilm, id);
        Optional<Film> film = result.stream().findFirst();
        film.ifPresent(this::loadGenresAndLikes);
        return film;
    }

    @Override
    public Film create(Film film) {
        String sql = "INSERT INTO movies (name, description, release_date, duration, mpa_id) VALUES (?, ?, ?, ?, ?)";
        GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            var ps = connection.prepareStatement(sql, new String[]{"movie_id"});
            ps.setString(1, film.getName());
            ps.setString(2, film.getDescription());
            ps.setDate(3, Date.valueOf(film.getReleaseDate()));
            ps.setInt(4, film.getDuration());
            if (film.getMpa() != null) {
                ps.setInt(5, film.getMpa().getId());
            } else {
                ps.setNull(5, java.sql.Types.INTEGER);
            }
            return ps;
        }, keyHolder);
        film.setId(keyHolder.getKey().intValue());
        saveGenres(film);
        return film;
    }

    @Override
    public Film update(Film newFilm) {
        String sql = "UPDATE movies SET name = ?, description = ?, release_date = ?, duration = ?, mpa_id = ? WHERE movie_id = ?";
        jdbcTemplate.update(connection -> {
            var ps = connection.prepareStatement(sql);
            ps.setString(1, newFilm.getName());
            ps.setString(2, newFilm.getDescription());
            ps.setDate(3, Date.valueOf(newFilm.getReleaseDate()));
            ps.setInt(4, newFilm.getDuration());
            if (newFilm.getMpa() != null) {
                ps.setInt(5, newFilm.getMpa().getId());
            } else {
                ps.setNull(5, java.sql.Types.INTEGER);
            }
            ps.setInt(6, newFilm.getId());
            return ps;
        });

        jdbcTemplate.update("DELETE FROM movies_genre WHERE movie_id = ?", newFilm.getId());
        saveGenres(newFilm);
        return newFilm;
    }

    @Override
    public void delete(int id) {
        jdbcTemplate.update("DELETE FROM movies WHERE movie_id = ?", id);
    }

    @Override
    public void addLike(int filmId, int userId) {
        String sql = "INSERT INTO likes (movie_id, user_id) VALUES (?, ?)";
        jdbcTemplate.update(sql, filmId, userId);
    }

    @Override
    public void removeLike(int filmId, int userId) {
        String sql = "DELETE FROM likes WHERE movie_id = ? AND user_id = ?";
        jdbcTemplate.update(sql, filmId, userId);
    }

    @Override
    public List<Film> getPopularFilms(int count) {
        String sql = """
                SELECT m.*, COUNT(l.user_id) AS likes_count
                FROM movies m
                LEFT JOIN likes l ON m.movie_id = l.movie_id
                GROUP BY m.movie_id
                ORDER BY likes_count DESC
                LIMIT ?
                """;
        List<Film> films = jdbcTemplate.query(sql, this::mapRowToFilm, count);
        films.forEach(this::loadGenresAndLikes);
        return films;
    }

    private void saveGenres(Film film) {
        if (film.getGenres() == null || film.getGenres().isEmpty()) {
            return;
        }
        String sql = "INSERT INTO movies_genre (movie_id, genre_id) VALUES (?, ?)";
        for (Genre genre : film.getGenres()) {
            jdbcTemplate.update(sql, film.getId(), genre.getId());
        }
    }

    private void loadGenresAndLikes(Film film) {
        String genresSql = "SELECT g.* FROM genre g " +
                "JOIN movies_genre mg ON g.genre_id = mg.genre_id " +
                "WHERE mg.movie_id = ?";
        List<Genre> genres = jdbcTemplate.query(genresSql, this::mapRowToGenre, film.getId());
        film.setGenres(new LinkedHashSet<>(genres));

        String likesSql = "SELECT user_id FROM likes WHERE movie_id = ?";
        List<Integer> likes = jdbcTemplate.queryForList(likesSql, Integer.class, film.getId());
        film.setLikes(new HashSet<>(likes));

        if (film.getMpa() != null) {
            String mpaSql = "SELECT * FROM mpa WHERE mpa_id = ?";
            List<Mpa> mpaResult = jdbcTemplate.query(mpaSql, this::mapRowToMpa, film.getMpa().getId());
            mpaResult.stream().findFirst().ifPresent(film::setMpa);
        }
    }

    private Film mapRowToFilm(ResultSet rs, int rowNum) throws SQLException {
        Film film = new Film();
        film.setId(rs.getInt("movie_id"));
        film.setName(rs.getString("name"));
        film.setDescription(rs.getString("description"));
        film.setReleaseDate(rs.getDate("release_date").toLocalDate());
        film.setDuration(rs.getInt("duration"));

        int mpaId = rs.getInt("mpa_id");
        if (!rs.wasNull()) {
            Mpa mpa = new Mpa();
            mpa.setId(mpaId);
            film.setMpa(mpa);
        }
        return film;
    }

    private Genre mapRowToGenre(ResultSet rs, int rowNum) throws SQLException {
        Genre genre = new Genre();
        genre.setId(rs.getInt("genre_id"));
        genre.setName(rs.getString("name"));
        return genre;
    }

    private Mpa mapRowToMpa(ResultSet rs, int rowNum) throws SQLException {
        Mpa mpa = new Mpa();
        mpa.setId(rs.getInt("mpa_id"));
        mpa.setName(rs.getString("name"));
        return mpa;
    }
}