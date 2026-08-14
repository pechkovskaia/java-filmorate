package ru.yandex.practicum.filmorate;

import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import ru.yandex.practicum.filmorate.dal.FilmDbStorage;
import ru.yandex.practicum.filmorate.dal.UserDbStorage;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Genre;
import ru.yandex.practicum.filmorate.model.Mpa;
import ru.yandex.practicum.filmorate.model.User;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@JdbcTest
@AutoConfigureTestDatabase
@Import({UserDbStorage.class, FilmDbStorage.class})
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class FilmorateApplicationTests {

    private final UserDbStorage userStorage;
    private final FilmDbStorage filmStorage;

    private User makeUser(String email, String login) {
        User user = new User();
        user.setEmail(email);
        user.setLogin(login);
        user.setName(login);
        user.setBirthday(LocalDate.of(2000, 1, 1));
        return user;
    }

    private Film makeFilm(String name) {
        Film film = new Film();
        film.setName(name);
        film.setDescription("Описание " + name);
        film.setReleaseDate(LocalDate.of(2010, 5, 5));
        film.setDuration(100);
        return film;
    }

    //UserDbStorage

    @Test
    void testCreateAndFindUserById() {
        User created = userStorage.create(makeUser("test1@test.com", "login1"));

        Optional<User> found = userStorage.findById(created.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getEmail()).isEqualTo("test1@test.com");
        assertThat(found.get().getLogin()).isEqualTo("login1");
    }

    @Test
    void testFindUserByIdNotFound() {
        Optional<User> found = userStorage.findById(9999);

        assertThat(found).isEmpty();
    }

    @Test
    void testFindAllUsers() {
        userStorage.create(makeUser("test2@test.com", "login2"));
        userStorage.create(makeUser("test3@test.com", "login3"));

        Collection<User> users = userStorage.findAll();

        assertThat(users).hasSize(2);
    }

    @Test
    void testCreateUser() {
        User newUser = makeUser("create@test.com", "createlogin");

        User created = userStorage.create(newUser);

        assertThat(created.getId()).isNotNull();
        assertThat(created.getEmail()).isEqualTo("create@test.com");
        assertThat(created.getLogin()).isEqualTo("createlogin");
    }

    @Test
    void testUpdateUser() {
        User created = userStorage.create(makeUser("test4@test.com", "login4"));
        created.setName("Новое имя");

        User updated = userStorage.update(created);
        Optional<User> found = userStorage.findById(updated.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getName()).isEqualTo("Новое имя");
    }

    @Test
    void testDeleteUser() {
        User created = userStorage.create(makeUser("test5@test.com", "login5"));

        userStorage.delete(created.getId());
        Optional<User> found = userStorage.findById(created.getId());

        assertThat(found).isEmpty();
    }

    @Test
    void testAddAndGetFriends() {
        User user1 = userStorage.create(makeUser("test6@test.com", "login6"));
        User user2 = userStorage.create(makeUser("test7@test.com", "login7"));

        userStorage.addFriend(user1.getId(), user2.getId());
        List<User> friends = userStorage.getFriends(user1.getId());
        assertThat(friends).extracting(User::getId).containsExactly(user2.getId());
    }

    @Test
    void testRemoveFriend() {
        User user1 = userStorage.create(makeUser("test8@test.com", "login8"));
        User user2 = userStorage.create(makeUser("test9@test.com", "login9"));
        userStorage.addFriend(user1.getId(), user2.getId());

        userStorage.removeFriend(user1.getId(), user2.getId());
        List<User> friends = userStorage.getFriends(user1.getId());
        assertThat(friends).isEmpty();
    }

    //FilmDbStorage

    @Test
    void testCreateAndFindFilmById() {
        Film created = filmStorage.create(makeFilm("Фильм 1"));

        Optional<Film> found = filmStorage.findById(created.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getName()).isEqualTo("Фильм 1");
    }

    @Test
    void testFindFilmByIdNotFound() {
        Optional<Film> found = filmStorage.findById(9999);

        assertThat(found).isEmpty();
    }

    @Test
    void testFindAllFilms() {
        filmStorage.create(makeFilm("Фильм 2"));
        filmStorage.create(makeFilm("Фильм 3"));

        Collection<Film> films = filmStorage.findAll();

        assertThat(films).hasSize(2);
    }

    @Test
    void testCreateFilmWithMpaAndGenres() {
        Film film = makeFilm("Фильм с рейтингом");
        Mpa mpa = new Mpa();
        mpa.setId(1);
        film.setMpa(mpa);
        Genre genre = new Genre();
        genre.setId(1);
        film.setGenres(Set.of(genre));

        Film created = filmStorage.create(film);
        Optional<Film> found = filmStorage.findById(created.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getMpa().getId()).isEqualTo(1);
        assertThat(found.get().getGenres()).hasSize(1);
    }

    @Test
    void testUpdateFilm() {
        Film created = filmStorage.create(makeFilm("Фильм 4"));
        created.setName("Обновлённое название");

        Film updated = filmStorage.update(created);
        Optional<Film> found = filmStorage.findById(updated.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getName()).isEqualTo("Обновлённое название");
    }

    @Test
    void testDeleteFilm() {
        Film created = filmStorage.create(makeFilm("Фильм 5"));

        filmStorage.delete(created.getId());
        Optional<Film> found = filmStorage.findById(created.getId());

        assertThat(found).isEmpty();
    }

    @Test
    void testAddAndRemoveLike() {
        Film film = filmStorage.create(makeFilm("Фильм 6"));
        User user = userStorage.create(makeUser("liker@test.com", "liker"));

        filmStorage.addLike(film.getId(), user.getId());
        Optional<Film> afterLike = filmStorage.findById(film.getId());
        assertThat(afterLike).isPresent();
        assertThat(afterLike.get().getLikes()).contains(user.getId());

        filmStorage.removeLike(film.getId(), user.getId());
        Optional<Film> afterRemove = filmStorage.findById(film.getId());
        assertThat(afterRemove).isPresent();
        assertThat(afterRemove.get().getLikes()).doesNotContain(user.getId());
    }

    @Test
    void testGetPopularFilms() {
        Film popularFilm = filmStorage.create(makeFilm("Популярный фильм"));
        filmStorage.create(makeFilm("Непопулярный фильм"));
        User user1 = userStorage.create(makeUser("pop1@test.com", "pop1"));
        User user2 = userStorage.create(makeUser("pop2@test.com", "pop2"));

        filmStorage.addLike(popularFilm.getId(), user1.getId());
        filmStorage.addLike(popularFilm.getId(), user2.getId());

        List<Film> popular = filmStorage.getPopularFilms(10);

        assertThat(popular).isNotEmpty();
        assertThat(popular.getFirst().getId()).isEqualTo(popularFilm.getId());
    }
}