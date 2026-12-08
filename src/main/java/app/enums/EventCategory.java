package app.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public enum EventCategory {

    // --- Miscellaneous ---
    CASINO_GAMING("Casino/Gaming", MainCategory.OTHER),
    COMMUNITY_CIVIC("Community/Civic", MainCategory.OTHER,
            "Charity & Causes", "Fundraiser", "Animal Welfare", "Disaster Relief", "Human Rights",
            "International Aid", "Poverty", "Environment & Sustainability",
            "Government & Politics", "Local Government", "National Government"),
    COMMUNITY_CULTURAL("Community/Cultural", MainCategory.OTHER,
            "Community & Culture", "City / Town", "County", "Heritage", "Historic", "Language", "Nationality"),
    FAIRS_FESTIVALS("Fairs & Festivals", MainCategory.FESTIVALS_FOOD, "Festival or Fair"),
    FOOD_DRINK("Food & Drink", MainCategory.FESTIVALS_FOOD, "Beer", "Coffee", "Food", "Spirits", "Wine"),
    HEALTH_WELLNESS("Health/Wellness", MainCategory.OTHER,
            "Health & Wellness", "Diet", "Medical", "Meditation", "Mental health", "Mindfulness",
            "Personal health", "Spa", "Yoga"),
    HOBBY_SPECIAL_INTEREST_EXPOS("Hobby/Special Interest Expos", MainCategory.OTHER,
            "Tradeshow, Consumer Show, or Expo"),
    ICE_SHOWS("Ice Shows", MainCategory.FAMILY),
    LECTURE_SEMINAR("Lecture/Seminar", MainCategory.WORKSHOPS_TALKS,
            "Lecture", "Public Speaker", "Seminar or Talk"),
    PSYCHICS_MEDIUMS_HYPNOTISTS("Psychics/Mediums/Hypnotists", MainCategory.OTHER, "Mysticism & Occult"),
    SPECIAL_INTEREST_HOBBY("Special Interest/Hobby", MainCategory.WORKSHOPS_TALKS,
            "Hobbies & Special Interests", "Comics", "Home & Lifestyle", "Home & Garden", "Pets & Animals",
            "Cars, Boat & Air", "Car", "Boat", "Motorcycle / ATV", "Train", "Air"),

    // --- Sports ---
    AQUATICS("Aquatics", MainCategory.SPORTS),
    ATHLETIC_RACES("Athletic Races", MainCategory.SPORTS, "Running", "Race or Endurance Event"),
    BADMINTON("Badminton", MainCategory.SPORTS),
    BANDY("Bandy", MainCategory.SPORTS),
    BASEBALL("Baseball", MainCategory.SPORTS),
    BASKETBALL("Basketball", MainCategory.SPORTS),
    BIATHLON("Biathlon", MainCategory.SPORTS),
    BODY_BUILDING("Body Building", MainCategory.SPORTS),
    BOXING("Boxing", MainCategory.SPORTS),
    CRICKET("Cricket", MainCategory.SPORTS),
    CURLING("Curling", MainCategory.SPORTS),
    CYCLING("Cycling", MainCategory.SPORTS, "Mountain Biking"),
    EQUESTRIAN("Equestrian", MainCategory.SPORTS),
    ESPORTS("eSports", MainCategory.SPORTS, "Gaming"),
    EXTREME("Extreme", MainCategory.SPORTS, "Skydiving", "Obstacle Course"),
    FIELD_HOCKEY("Field Hockey", MainCategory.SPORTS),
    FITNESS("Fitness", MainCategory.SPORTS,
            "Sports & Fitness", "Exercise", "Weightlifting", "Pole Dancing", "Walking", "Camps"),
    FLOORBALL("Floorball", MainCategory.SPORTS),
    FOOTBALL("Football", MainCategory.SPORTS, "American Football"),
    GOLF("Golf", MainCategory.SPORTS),
    GYMNASTICS("Gymnastics", MainCategory.SPORTS),
    HANDBALL("Handball", MainCategory.SPORTS),
    HOCKEY("Hockey", MainCategory.SPORTS),
    ICE_SKATING("Ice Skating", MainCategory.SPORTS),
    INDOOR_SOCCER("Indoor Soccer", MainCategory.SPORTS, "Futsal"),
    LACROSSE("Lacrosse", MainCategory.SPORTS),
    MARTIAL_ARTS("Martial Arts", MainCategory.SPORTS, "Fighting & Martial Arts"),
    MOTORSPORTS_RACING("Motorsports/Racing", MainCategory.SPORTS, "Motorsports"),
    NETBALL("Netball", MainCategory.SPORTS),
    RODEO("Rodeo", MainCategory.SPORTS),
    ROLLER_DERBY("Roller Derby", MainCategory.SPORTS),
    ROLLER_HOCKEY("Roller Hockey", MainCategory.SPORTS),
    RUGBY("Rugby", MainCategory.SPORTS),
    SKI_JUMPING("Ski Jumping", MainCategory.SPORTS),
    SKIING("Skiing", MainCategory.SPORTS, "Snow Sports", "Winter Sports"),
    SOCCER("Soccer", MainCategory.SPORTS),
    SOFTBALL("Softball", MainCategory.SPORTS),
    SQUASH("Squash", MainCategory.SPORTS),
    SURFING("Surfing", MainCategory.SPORTS),
    SWIMMING("Swimming", MainCategory.SPORTS, "Swimming & Water Sports"),
    TABLE_TENNIS("Table Tennis", MainCategory.SPORTS),
    TENNIS("Tennis", MainCategory.SPORTS),
    TOROS("Toros", MainCategory.SPORTS),
    TRACK_FIELD("Track & Field", MainCategory.SPORTS),
    VOLLEYBALL("Volleyball", MainCategory.SPORTS),
    WATERPOLO("Waterpolo", MainCategory.SPORTS),
    WRESTLING("Wrestling", MainCategory.SPORTS),
    RINGUETTE("Ringuette", MainCategory.SPORTS),
    PADEL("Padel", MainCategory.SPORTS),
    CHEERLEADING("Cheerleading", MainCategory.SPORTS),
    DIVING("Diving", MainCategory.SPORTS),
    PICKLEBALL("Pickleball", MainCategory.SPORTS),

    // --- Music ---
    ALTERNATIVE("Alternative", MainCategory.MUSIC),
    BALLADS_ROMANTIC("Ballads/Romantic", MainCategory.MUSIC),
    BLUES("Blues", MainCategory.MUSIC),
    CHANSON_FRANCAISE("Chanson Francaise", MainCategory.MUSIC),
    CHILDRENS_MUSIC("Children's Music", MainCategory.FAMILY),
    CLASSICAL("Classical", MainCategory.MUSIC, "Orchestra"),
    COUNTRY("Country", MainCategory.MUSIC),
    DANCE_ELECTRONIC("Dance/Electronic", MainCategory.MUSIC,
            "EDM / Electronic", "Electro", "Trance", "DnB", "Garage", "Hardcore", "Disco"),
    FOLK("Folk", MainCategory.MUSIC),
    HIP_HOP_RAP("Hip-Hop/Rap", MainCategory.MUSIC, "Hip Hop / Rap"),
    INDIE("Indie", MainCategory.MUSIC),
    JAZZ("Jazz", MainCategory.MUSIC),
    LATIN("Latin", MainCategory.MUSIC),
    MEDIEVAL_RENAISSANCE("Medieval/Renaissance", MainCategory.MUSIC, "Medieval", "Renaissance"),
    METAL("Metal", MainCategory.MUSIC),
    NEW_AGE("New Age", MainCategory.MUSIC),
    OTHER_MUSIC("Other Music", MainCategory.MUSIC, "Live", "Concert or Performance"),
    POP("Pop", MainCategory.MUSIC, "Top 40"),
    R_AND_B("R&B", MainCategory.MUSIC),
    REGGAE("Reggae", MainCategory.MUSIC),
    RELIGIOUS("Religious", MainCategory.MUSIC, "Religious / Spiritual"),
    ROCK("Rock", MainCategory.MUSIC),
    WORLD("World", MainCategory.MUSIC),

    // --- Nightlife ---
    TECHNO("Techno", MainCategory.NIGHTLIFE),
    HOUSE("House", MainCategory.NIGHTLIFE),
    PARTY_CLUB("Party/Club Night", MainCategory.NIGHTLIFE,
            "Party", "Club Night", "Party or Social Gathering", "Dating"),

    // --- Arts & Theatre ---
    CHILDRENS_THEATRE("Children's Theatre", MainCategory.FAMILY),
    CIRCUS_SPECIALTY_ACTS("Circus & Specialty Acts", MainCategory.ARTS_THEATRE, "Circus"),
    CULTURAL("Cultural", MainCategory.ARTS_THEATRE),
    DANCE("Dance", MainCategory.ARTS_THEATRE, "Ballet"),
    ESPECTACULO("Espectaculo", MainCategory.ARTS_THEATRE),
    FASHION("Fashion", MainCategory.ARTS_THEATRE,
            "Fashion & Beauty", "Accessories", "Beauty", "Bridal"),
    FINE_ART("Fine Art", MainCategory.ARTS_THEATRE,
            "Performing & Visual Arts", "Painting", "Sculpture", "Craft", "Design", "Jewelry"),
    LITERARY_ARTS("Literary Arts", MainCategory.ARTS_THEATRE, "Books"),
    MAGIC_ILLUSION("Magic & Illusion", MainCategory.ARTS_THEATRE),
    MISCELLANEOUS_THEATRE("Miscellaneous Theatre", MainCategory.ARTS_THEATRE),
    MUSICAL("Musical", MainCategory.ARTS_THEATRE),
    OPERA("Opera", MainCategory.ARTS_THEATRE),
    PERFORMANCE_ART("Performance Art", MainCategory.ARTS_THEATRE),
    PUPPETRY("Puppetry", MainCategory.FAMILY),
    SPECTACULAR("Spectacular", MainCategory.ARTS_THEATRE),
    THEATRE("Theatre", MainCategory.ARTS_THEATRE),
    VARIETY("Variety", MainCategory.ARTS_THEATRE, "Show"),

    // --- Film ---
    ACTION_ADVENTURE("Action/Adventure", MainCategory.FILM),
    ANIMATION("Animation", MainCategory.FILM, "Anime"),
    ARTHOUSE("Arthouse", MainCategory.FILM),
    CINEMA("Cinema", MainCategory.FILM,
            "Film", "Film, Media & Television", "TV", "Screening"),
    DOCUMENTARY("Documentary", MainCategory.FILM),
    DRAMA("Drama", MainCategory.FILM),
    FOREIGN("Foreign", MainCategory.FILM),
    HORROR("Horror", MainCategory.FILM),
    SCIENCE_FICTION("Science Fiction", MainCategory.FILM),
    URBAN("Urban", MainCategory.FILM),

    // --- Workshops & Talks ---
    WORKSHOP("Workshop", MainCategory.WORKSHOPS_TALKS,
            "Class, Training, or Workshop", "Baking", "Cooking", "DIY", "Drawing & Painting",
            "Knitting", "Photography"),
    TALK_CONFERENCE("Talk/Conference", MainCategory.WORKSHOPS_TALKS,
            "Conference", "Convention", "Meeting or Networking Event",
            "Business & Professional", "Career", "Educators", "Finance", "Investment", "Leadership",
            "Media", "Non Profit & NGOs", "Real Estate", "Sales & Marketing", "Startups & Small Business",
            "Science & Technology", "Biotech", "High Tech", "Medicine", "Mobile", "Robotics",
            "Science", "Social Media"),

    // --- Other categories ---
    COMEDY("Comedy", MainCategory.COMEDY, "Stand-up", "Stand-up Comedy"),
    FAMILY("Family", MainCategory.FAMILY,
            "Family & Education", "Children & Youth", "Baby", "Parenting"),
    HOLIDAY("Holiday", MainCategory.FESTIVALS_FOOD,
            "Seasonal & Holiday", "Christmas", "Easter", "Autumn Events", "Halloween / Haunt",
            "New Year's Eve", "Chanukkah", "Royal Jubilee", "St Patrick's Day", "Thanksgiving"),
    LGBTQ("LGBTQ+", MainCategory.OTHER, "LGBTQ"),
    MISCELLANEOUS("Miscellaneous", MainCategory.OTHER),
    MULTIMEDIA("Multimedia", MainCategory.OTHER),
    MUSIC("Music", MainCategory.MUSIC),
    OUTDOORS_TOURS("Outdoors & Tours", MainCategory.OTHER,
            "Travel & Outdoors", "Canoeing", "Climbing", "Hiking", "Hunting & Fishing", "Kayaking",
            "Rafting", "Travel", "Zoo", "Tour", "Attraction"),

    // --- Default ---
    OTHERS("Other", MainCategory.OTHER, "Undefined");

    private final String label;
    private final MainCategory main;
    private final String[] aliases;

    EventCategory(String label, MainCategory main, String... aliases) {
        this.label = label;
        this.main = main;
        this.aliases = aliases;
    }

    @JsonValue
    public String getLabel() {
        return label;
    }

    public MainCategory getMain() {
        return main;
    }

    // --- Lookups ---

    private static final Map<String, EventCategory> BY_LABEL = new HashMap<>();
    private static final Map<MainCategory, List<EventCategory>> BY_MAIN = new EnumMap<>(MainCategory.class);

    static {
        for (EventCategory category : values()) {
            register(category.label, category);
            for (String alias : category.aliases) {
                register(alias, category);
            }
            BY_MAIN.computeIfAbsent(category.main, m -> new ArrayList<>()).add(category);
        }
    }

    private static void register(String key, EventCategory category) {
        EventCategory existing = BY_LABEL.put(key.toLowerCase(), category);
        if (existing != null && existing != category) {
            throw new IllegalStateException(
                    "Category label/alias \"" + key + "\" is used by both " + existing + " and " + category);
        }
    }

    /** All subcategories under one main category, e.g. every music genre. */
    public static List<EventCategory> ofMain(MainCategory main) {
        return BY_MAIN.getOrDefault(main, List.of());
    }

    /** Label or alias from an API (case-insensitive). Unknown or null gives OTHERS. */
    @JsonCreator
    public static EventCategory fromLabel(String label) {
        if (label == null) return OTHERS;
        return BY_LABEL.getOrDefault(label.trim().toLowerCase(), OTHERS);
    }

    /** Label, alias or enum name (e.g. "HIP_HOP_RAP"). Unknown gives null. */
    public static EventCategory findByLabelOrName(String categoryInput) {
        if (categoryInput == null) return null;

        EventCategory byLabel = BY_LABEL.get(categoryInput.trim().toLowerCase());
        if (byLabel != null) return byLabel;

        try {
            return EventCategory.valueOf(categoryInput.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
