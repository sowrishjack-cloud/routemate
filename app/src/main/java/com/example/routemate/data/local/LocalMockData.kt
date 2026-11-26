package com.example.routemate.data.local

import com.example.routemate.R
import com.example.routemate.data.remote.LearningResourceDto
import com.example.routemate.data.repository.HomeFeedData
import com.example.routemate.models.Rider
import com.example.routemate.models.Team
import com.example.routemate.screens.NearbyRiderItem
import com.example.routemate.screens.PopularDestination
import com.example.routemate.screens.RecommendedRide

object LocalMockData {
    val sampleRiders = listOf(
        Rider(
            id = "1",
            name = "Arjun Kumar",
            destination = "Pondicherry",
            dates = "Nov 8-9",
            level = "Experienced",
            budget = 2500,
            description = "Coastal ride and relaxed pace with sunset cafe stops.",
            startingPoint = "Chennai",
            distance = "160 km",
            duration = "3.5 hrs",
            meetingPoint = ""
        ),
        Rider(
            id = "2",
            name = "Meera Rao",
            destination = "Yelagiri",
            dates = "Nov 14-15",
            level = "Intermediate",
            budget = 1800,
            description = "Hills and sunrise ride with multiple viewpoint stops.",
            startingPoint = "Vellore",
            distance = "90 km",
            duration = "2.5 hrs",
            meetingPoint = "Vellore New Bus Stand"
        ),
        Rider(
            id = "3",
            name = "Karthik Raja",
            destination = "Ooty",
            dates = "Nov 20-22",
            level = "Experienced",
            budget = 4500,
            description = "Mountain roads, hairpin bend guidance, and photography.",
            startingPoint = "Coimbatore",
            distance = "85 km",
            duration = "3 hrs",
            meetingPoint = "Mettupalayam Junction"
        ),
        Rider(
            id = "4",
            name = "Priya Sharma",
            destination = "Chennai",
            dates = "Nov 2",
            level = "Beginner",
            budget = 900,
            description = "Day ride and easy beginner-friendly pace along bypass.",
            startingPoint = "Kanchipuram",
            distance = "70 km",
            duration = "1.5 hrs",
            meetingPoint = "Silk City Highway Plaza"
        ),
        Rider(
            id = "5",
            name = "Rahul Verma",
            destination = "Goa",
            dates = "Dec 5-8",
            level = "Intermediate",
            budget = 6000,
            description = "Beach route, coastal highway exploration, and food stops.",
            startingPoint = "Bengaluru",
            distance = "560 km",
            duration = "10 hrs",
            meetingPoint = "Nelamangala Highway Junction"
        ),
        Rider(
            id = "6",
            name = "Sneha Menon",
            destination = "Coorg",
            dates = "Dec 12-14",
            level = "Intermediate",
            budget = 3500,
            description = "Coffee estates, misty winding curves, and waterfall visit.",
            startingPoint = "Mysore",
            distance = "120 km",
            duration = "3 hrs",
            meetingPoint = "Hunsur Road, Mysore"
        ),
        Rider(
            id = "7",
            name = "Vikram Patel",
            destination = "Munnar",
            dates = "Dec 18-20",
            level = "Experienced",
            budget = 5000,
            description = "Mist, tea garden panoramas, and challenging hairpins.",
            startingPoint = "Kochi",
            distance = "130 km",
            duration = "4 hrs",
            meetingPoint = "Aluva Bypass, Kochi"
        ),
        Rider(
            id = "8",
            name = "Aakash Singhania",
            destination = "Leh Ladakh",
            dates = "Jun 10-25",
            level = "Experienced",
            budget = 35000,
            description = "High altitude mountain passes, Khardung La, and adventure trails.",
            startingPoint = "Delhi",
            distance = "2100 km",
            duration = "7 days",
            meetingPoint = "Kashmir Gate, Delhi"
        ),
        Rider(
            id = "9",
            name = "Tanya Gill",
            destination = "Spiti Valley",
            dates = "Jul 5-15",
            level = "Experienced",
            budget = 28000,
            description = "Rugged Himalayan terrain, ancient monasteries, and camping.",
            startingPoint = "Chandigarh",
            distance = "750 km",
            duration = "4 days",
            meetingPoint = "Zirakpur, Chandigarh"
        ),
        Rider(
            id = "10",
            name = "Kiran Das",
            destination = "Kodaikanal",
            dates = "Dec 22-24",
            level = "Intermediate",
            budget = 4000,
            description = "Pine forests, misty curves, and lake road cruising.",
            startingPoint = "Madurai",
            distance = "120 km",
            duration = "3 hrs",
            meetingPoint = "Mattuthavani, Madurai"
        )
    )

    val sampleTeams = listOf(
        Team(
            id = "1",
            name = "Coastal Weekend Crew",
            destination = "Pondicherry",
            dates = "Nov 8-9",
            route = "Chennai - Mahabalipuram - Pondicherry",
            budget = 2500,
            members = 4,
            target = 6,
            level = "All levels",
            description = "Looking for 2 more riders to complete our coastal formation. Scenic cafes and relaxed pace.",
            startingPoint = "Chennai",
            distance = "160 km",
            duration = "3.5 hrs",
            meetingPoint = "Mahabalipuram Junction"
        ),
        Team(
            id = "2",
            name = "Hills and Coffee Ride",
            destination = "Yelagiri",
            dates = "Nov 14-15",
            route = "Vellore - Yelagiri",
            budget = 1800,
            members = 3,
            target = 5,
            level = "Beginner friendly",
            description = "Friendly pace with designated rest stops. Perfect for first-time hill riders.",
            startingPoint = "Vellore",
            distance = "90 km",
            duration = "2.5 hrs",
            meetingPoint = "Vellore Bypass Plaza"
        ),
        Team(
            id = "3",
            name = "Nilgiri Adventure",
            destination = "Ooty",
            dates = "Nov 20-22",
            route = "Coimbatore - Coonoor - Ooty",
            budget = 4500,
            members = 5,
            target = 6,
            level = "Intermediate+",
            description = "One seat left. Mountain riding experience preferred. Proper riding gear mandatory.",
            startingPoint = "Coimbatore",
            distance = "85 km",
            duration = "3 hrs",
            meetingPoint = "Mettupalayam Junction"
        ),
        Team(
            id = "4",
            name = "Goa Coastal Ride",
            destination = "Goa",
            dates = "Dec 5-8",
            route = "Pune - Kolhapur - Goa",
            budget = 6000,
            members = 4,
            target = 6,
            level = "Intermediate",
            description = "Two riders wanted for coastal highway run. Scenic stops, beach bonfires, and great food.",
            startingPoint = "Pune",
            distance = "450 km",
            duration = "8 hrs",
            meetingPoint = "Katraj Bypass, Pune"
        ),
        Team(
            id = "5",
            name = "Western Ghats Explorers",
            destination = "Chikmagalur",
            dates = "Dec 6-8",
            route = "Mangaluru - Hassan - Chikmagalur",
            budget = 5500,
            members = 3,
            target = 6,
            level = "Intermediate",
            description = "Exploring Mullayanagiri peak, coffee estates and scenic hairpin bends.",
            startingPoint = "Mangaluru",
            distance = "150 km",
            duration = "3.5 hrs",
            meetingPoint = "Mangaluru Highway Junction"
        ),
        Team(
            id = "6",
            name = "Kerala Coastal Riders",
            destination = "Kovalam",
            dates = "Dec 15-18",
            route = "Kochi - Varkala - Kovalam",
            budget = 4800,
            members = 4,
            target = 6,
            level = "Intermediate",
            description = "Scenic coastal highway run, clifftop cafes, and beach sunset rides.",
            startingPoint = "Kochi",
            distance = "240 km",
            duration = "5.5 hrs",
            meetingPoint = "Vytilla Junction"
        ),
        Team(
            id = "7",
            name = "Himalayan Adventure Crew",
            destination = "Jispa",
            dates = "Jun 20-25",
            route = "Manali - Jispa - Sissu",
            budget = 18000,
            members = 5,
            target = 8,
            level = "Experienced",
            description = "Cross the Atal Tunnel into Lahaul valley, high mountain rivers, and snow peaks.",
            startingPoint = "Manali",
            distance = "140 km",
            duration = "4.5 hrs",
            meetingPoint = "Mall Road, Manali"
        ),
        Team(
            id = "8",
            name = "Nilgiri Weekend Riders",
            destination = "Ooty",
            dates = "Nov 22-24",
            route = "Coimbatore - Ooty - Coonoor",
            budget = 4200,
            members = 4,
            target = 6,
            level = "Intermediate",
            description = "Hairpin bend guidance, cool tea estate air, and mountain viewpoint stops.",
            startingPoint = "Coimbatore",
            distance = "90 km",
            duration = "3 hrs",
            meetingPoint = "Mettupalayam"
        ),
        Team(
            id = "9",
            name = "Spiti Adventure Riders",
            destination = "Spiti Valley",
            dates = "Jul 10-18",
            route = "Shimla - Kaza - Spiti",
            budget = 24000,
            members = 3,
            target = 6,
            level = "Experienced",
            description = "Challenging high altitude mountain terrain, ancient monasteries, and rugged trails.",
            startingPoint = "Shimla",
            distance = "420 km",
            duration = "3 days",
            meetingPoint = "Shimla Bypass"
        ),
        Team(
            id = "10",
            name = "Rajasthan Desert Ride",
            destination = "Jaisalmer",
            dates = "Jan 10-15",
            route = "Jaipur - Jodhpur - Jaisalmer",
            budget = 14000,
            members = 4,
            target = 6,
            level = "Intermediate",
            description = "Golden dunes, royal forts, starry night campouts and highway straights.",
            startingPoint = "Jaipur",
            distance = "570 km",
            duration = "2 days",
            meetingPoint = "Ajmer Road Toll"
        ),
        Team(
            id = "11",
            name = "Ladakh Expedition",
            destination = "Pangong",
            dates = "Jul 1-8",
            route = "Leh - Nubra - Pangong",
            budget = 28000,
            members = 5,
            target = 8,
            level = "Experienced",
            description = "Khardung La, double-humped camels of Hunder and high-altitude blue lakes.",
            startingPoint = "Leh",
            distance = "450 km",
            duration = "4 days",
            meetingPoint = "Shanti Stupa Road"
        ),
        Team(
            id = "12",
            name = "Meghalaya Scenic Riders",
            destination = "Cherrapunji",
            dates = "Oct 15-18",
            route = "Guwahati - Shillong - Cherrapunji",
            budget = 6500,
            members = 3,
            target = 5,
            level = "All levels",
            description = "Living root bridges, roaring waterfalls and mist-draped mountain passes.",
            startingPoint = "Guwahati",
            distance = "160 km",
            duration = "5 hrs",
            meetingPoint = "Khanapara"
        ),
        Team(
            id = "13",
            name = "Karnataka Nature Riders",
            destination = "Coorg",
            dates = "Nov 28-30",
            route = "Mysuru - Kushalnagar - Coorg",
            budget = 4000,
            members = 4,
            target = 6,
            level = "Beginner friendly",
            description = "Lush coffee estates, winding estate curves and riverside campsite bonfires.",
            startingPoint = "Mysuru",
            distance = "120 km",
            duration = "3 hrs",
            meetingPoint = "Mysuru Ring Road Junction"
        )
    )

    val sampleLearning = listOf(
        LearningResourceDto(
            id = 1,
            icon = "🏍️",
            title = "Experienced Rider Mentorship",
            summary = "Connect with experienced riders to learn about route planning, motorcycle preparation, road conditions and long-distance riding.",
            category = "Mentorship",
            displayOrder = 1
        ),
        LearningResourceDto(
            id = 2,
            icon = "🪪",
            title = "Beginner Rider Guide",
            summary = "Start with familiar roads, practise braking and turning, wear protective equipment and ride within your ability.",
            category = "Guide",
            displayOrder = 2
        ),
        LearningResourceDto(
            id = 3,
            icon = "🔧",
            title = "Pre-Ride Checklist",
            summary = "Check tyres, brakes, lights, mirrors, chain, fuel, documents and helmet before starting your trip.",
            category = "Safety",
            displayOrder = 3
        ),
        LearningResourceDto(
            id = 4,
            icon = "🗺️",
            title = "Route Planning",
            summary = "Plan fuel stops, rest breaks, meeting points, accommodation and alternate routes before departure.",
            category = "Planning",
            displayOrder = 4
        ),
        LearningResourceDto(
            id = 5,
            icon = "👥",
            title = "Group Riding Rules",
            summary = "Agree on a lead rider, a sweep rider, hand signals and regrouping points. Maintain a safe distance.",
            category = "Group",
            displayOrder = 5
        ),
        LearningResourceDto(
            id = 6,
            icon = "🌧️",
            title = "Monsoon & Night Riding",
            summary = "Reduce speed, increase following distance, wear high-visibility gear and keep headlights clean.",
            category = "Weather",
            displayOrder = 6
        ),
        LearningResourceDto(
            id = 7,
            icon = "🚨",
            title = "Emergency Roadside Response",
            summary = "Carry basic tools, puncture kit, first-aid kit and emergency contact numbers on every ride.",
            category = "Emergency",
            displayOrder = 7
        )
    )

    val sampleHomeFeed = HomeFeedData(
        destinations = listOf(
            PopularDestination("Ooty", "Misty hills, tea estates & hairpin bends", R.drawable.img_ooty),
            PopularDestination("Coorg", "Coffee plantations & lush green waterfalls", R.drawable.img_coorg),
            PopularDestination("Munnar", "Endless tea valleys & cool mountain roads", R.drawable.img_munnar),
            PopularDestination("Goa", "Coastal highways & beach sunsets", R.drawable.img_goa),
            PopularDestination("Araku Valley", "Eastern ghats & scenic valley curves", R.drawable.img_araku)
        ),
        recommendedRides = listOf(
            RecommendedRide("Coimbatore → Ooty", "Nov 20 - 22, 2026", "85 km", 4500, "5 / 6 riders", "3", "Ooty", "Coimbatore", "3 hrs", "Mettupalayam Junction", "Ooty Mountain Pass Tour"),
            RecommendedRide("Mysuru → Coorg", "Dec 12 - 14, 2026", "120 km", 3500, "4 / 6 riders", "6", "Coorg", "Mysuru", "3 hrs", "Mysuru Ring Road", "Coorg Coffee Estate Tour"),
            RecommendedRide("Madurai → Kodaikanal", "Dec 22 - 24, 2026", "120 km", 4000, "3 / 5 riders", "10", "Kodaikanal", "Madurai", "3.5 hrs", "Mattuthavani", "Kodaikanal Pine Ridge Trail"),
            RecommendedRide("Chennai → Pondicherry", "Dec 15 - 16, 2026", "160 km", 2500, "4 / 6 riders", "1", "Pondicherry", "Chennai", "3.5 hrs", "Mahabalipuram Toll", "Pondicherry Coastal Cruise"),
            RecommendedRide("Hassan → Chikmagalur", "Dec 6 - 8, 2026", "80 km", 3800, "3 / 6 riders", "5", "Chikmagalur", "Hassan", "2 hrs", "Hassan Bypass", "Chikmagalur Peak Expedition")
        ),
        nearbyRiders = emptyList()
    )
}
