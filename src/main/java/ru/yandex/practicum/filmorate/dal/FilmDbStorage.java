package ru.yandex.practicum.filmorate.dal;

import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Component;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Genre;
import ru.yandex.practicum.filmorate.model.Mpa;
import ru.yandex.practicum.filmorate.storage.FilmStorage;

import java.sql.Date;
import java.sql.PreparedStatement;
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

        loadGenresAndLikes(films);

        return films;
    }

    @Override
    public Optional<Film> findById(int id) {
        String sql = "SELECT * FROM movies WHERE movie_id = ?";
        List<Film> result = jdbcTemplate.query(sql, this::mapRowToFilm, id);

        loadGenresAndLikes(result);

        return result.stream().findFirst();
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
        loadGenresAndLikes(films);
        return films;
    }

    private void saveGenres(Film film) {
        if (film.getGenres() == null || film.getGenres().isEmpty()) {
            return;
        }
        String sql = "INSERT INTO movies_genre (movie_id, genre_id) VALUES (?, ?)";
        List<Genre> genreList = new ArrayList<>(film.getGenres());

        jdbcTemplate.batchUpdate(sql, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement ps, int i) throws SQLException {
                ps.setInt(1, film.getId());
                ps.setInt(2, genreList.get(i).getId());
            }

            @Override
            public int getBatchSize() {
                return genreList.size();
            }
        });
    }

    private void loadGenresAndLikes(List<Film> films) {
        if (films.isEmpty()) {
            return;
        }

        Map<Integer, Set<Genre>> genresByFilmId = loadGenres();
        Map<Integer, Set<Integer>> likesByFilmId = loadLikes();
        Map<Integer, Mpa> mpaById = loadMpa(); // НОВОЕ

        for (Film film : films) {
            film.setGenres(
                    genresByFilmId.getOrDefault(film.getId(), new LinkedHashSet<>())
            );

            film.setLikes(
                    likesByFilmId.getOrDefault(film.getId(), new HashSet<>())
            );

            if (film.getMpa() != null) {
                Mpa fullMpa = mpaById.get(film.getMpa().getId());
                if (fullMpa != null) {
                    film.setMpa(fullMpa);
                }
            }
        }
    }

    private Map<Integer, Set<Genre>> loadGenres() {
        String sql = """
            SELECT mg.movie_id, g.genre_id, g.name
            FROM movies_genre mg
            JOIN genre g ON mg.genre_id = g.genre_id
            """;

        Map<Integer, Set<Genre>> genresByFilmId = new HashMap<>();

        jdbcTemplate.query(sql, rs -> {
            int filmId = rs.getInt("movie_id");

            Genre genre = new Genre();
            genre.setId(rs.getInt("genre_id"));
            genre.setName(rs.getString("name"));

            genresByFilmId
                    .computeIfAbsent(filmId, id -> new LinkedHashSet<>())
                    .add(genre);
        });

        return genresByFilmId;
    }

    private Map<Integer, Set<Integer>> loadLikes() {
        String sql = "SELECT movie_id, user_id FROM likes";

        Map<Integer, Set<Integer>> likesByFilmId = new HashMap<>();

        jdbcTemplate.query(sql, rs -> {
            int filmId = rs.getInt("movie_id");
            int userId = rs.getInt("user_id");

            likesByFilmId
                    .computeIfAbsent(filmId, id -> new HashSet<>())
                    .add(userId);
        });

        return likesByFilmId;
    }

    private Map<Integer, Mpa> loadMpa() {
        String sql = "SELECT * FROM mpa";
        Map<Integer, Mpa> mpaById = new HashMap<>();

        jdbcTemplate.query(sql, rs -> {
            Mpa mpa = mapRowToMpa(rs, 0);
            mpaById.put(mpa.getId(), mpa);
        });

        return mpaById;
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