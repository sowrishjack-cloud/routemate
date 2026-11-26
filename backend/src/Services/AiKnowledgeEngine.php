<?php
declare(strict_types=1);

namespace RouteMate\Services;

class AiKnowledgeEngine {

    /**
     * Answer any motorcycle, touring, gear, maintenance, technique, route, or general travel question
     */
    public function answer(string $query, array $context = []): ?array {
        $q = trim(strtolower($query));

        // 1. Riding Gear & Protection (ATGATT)
        if (preg_match('/\b(helmet|helmets|visors?|pinlock|ece\s*22\.06|dot\s+helmet|isi\s+helmet)\b/i', $q)) {
            return [
                'text' => "🪖 **Motorcycle Helmet Guide & Touring Recommendations**\n\n" .
                    "• **Safety Certification:** Prioritize **ECE 22.06** certified helmets over basic DOT or standard ISI. ECE 22.06 tests for oblique rotational impacts that cause concussions.\n" .
                    "• **Helmet Type:**\n" .
                    "  - **Full-Face (Best Protection):** 45% of all motorcycle impacts occur on the chin bar. Full-face offers maximum structural integrity and wind noise isolation.\n" .
                    "  - **Modular / Flip-up:** Convenient for hydration and toll stops, but slightly heavier.\n" .
                    "• **Crucial Touring Features:**\n" .
                    "  - **Pinlock 70/120 Anti-Fog Lens:** Mandatory for mountain mist (Ooty, Munnar) and rain to prevent breath fogging.\n" .
                    "  - **Double-D Ring Fastener:** Safest strap mechanism; will never fail under vibration.\n" .
                    "  - **Emergency Cheek Pad Release:** Allows paramedics to remove helmet without twisting neck.\n" .
                    "• **Replacement Rule:** Replace helmet every **5 years** (impact EPS degrades) or immediately after any crash/drop from height.",
                'actions' => [
                    ['actionId' => 'CHECKLIST', 'label' => 'Pre-Ride Checklist', 'icon' => '📋', 'actionType' => 'CHECKLIST']
                ]
            ];
        }

        if (preg_match('/\b(jacket|jackets|riding\s+jacket|armor|armour|level\s*1|level\s*2|ce\s+level)\b/i', $q)) {
            return [
                'text' => "🛡️ **Riding Jackets & Body Armor Guide**\n\n" .
                    "• **CE Level 1 vs Level 2 Armor:**\n" .
                    "  - **Level 2 (Recommended):** Transmits less than 9 kN of impact force (50% safer than Level 1). Always upgrade back and chest protectors to Level 2.\n" .
                    "• **Jacket Material Types:**\n" .
                    "  - **Mesh Jackets:** Best for South Indian heat & humidity (Chennai, Bangalore, Goa). Provides maximum airflow with 600D Cordura reinforcement at abrasion zones.\n" .
                    "  - **All-Weather 3-Layer Touring Jackets:** Feature removable thermal fleece and waterproof rain liners (ideal for Ladakh, Spiti, and winter rides).\n" .
                    "• **Essential Coverage:** Elbows, shoulders, full spine, and dual-chest protectors.\n" .
                    "• **Visibility:** Choose jackets with high-visibility neon panels and 3M Scotchlite reflective stripes for highway night visibility.",
                'actions' => [
                    ['actionId' => 'CHECKLIST', 'label' => 'Safety Checklist', 'icon' => '📋', 'actionType' => 'CHECKLIST']
                ]
            ];
        }

        if (preg_match('/\b(gloves?|riding\s+gloves?|gauntlet|palm\s+sliders?)\b/i', $q)) {
            return [
                'text' => "🧤 **Motorcycle Riding Gloves Selection**\n\n" .
                    "• **Human Reflex:** When falling, the natural human reaction is to put hands out. Never ride without proper motorcycle gloves.\n" .
                    "• **Key Safety Features:**\n" .
                    "  - **TPU Palm Sliders (Scaphoid Protection):** When you land, palm sliders allow hands to slide across tarmac instead of gripping and snapping the scaphoid wrist bone.\n" .
                    "  - **Knuckle Protection:** Carbon fiber or hard TPU impact protectors.\n" .
                    "  - **Full Gauntlet vs Short Cuff:** Full gauntlets overlap jacket sleeves, preventing wrist skin exposure during high-speed slides.\n" .
                    "• **Touring Tip:** Carry two pairs: breathable mesh gloves for warm highway cruising, and waterproof thermal gloves for mountain rains.",
                'actions' => [
                    ['actionId' => 'CHECKLIST', 'label' => 'Gear Checklist', 'icon' => '📋', 'actionType' => 'CHECKLIST']
                ]
            ];
        }

        if (preg_match('/\b(boots?|riding\s+boots?|footwear|shoes?)\b/i', $q)) {
            return [
                'text' => "🥾 **Motorcycle Touring Boots Guide**\n\n" .
                    "• **Why Normal Sneakers Fail:** Regular running shoes fly off feet in 0.5 seconds during a crash, offering zero crush protection against a 200 kg falling motorcycle.\n" .
                    "• **Crucial Touring Boot Features:**\n" .
                    "  - **Rigid Ankle Torsion Protection:** Prevents ankle twisting and hyperextension.\n" .
                    "  - **Reinforced Steel/Composite Shank:** Running through the sole to stop transverse foot crushing.\n" .
                    "  - **Gear Shifter Pad:** Reinforced rubber patch on left toe prevents leather wear.\n" .
                    "  - **Waterproof Membrane:** Keeps feet dry through river crossings and monsoon downpours.\n" .
                    "• **Style:** Mid-calf adventure touring boots offer the best balance of crash protection and off-bike walking comfort.",
                'actions' => [
                    ['actionId' => 'CHECKLIST', 'label' => 'Safety Checklist', 'icon' => '📋', 'actionType' => 'CHECKLIST']
                ]
            ];
        }

        // 2. Riding Techniques & Dynamics
        if (preg_match('/\b(counter[\s-]?steering|how\s+to\s+turn|leaning|steering)\b/i', $q)) {
            return [
                'text' => "🏍️ **Countersteering: The Core Science of Motorcycle Turning**\n\n" .
                    "Above 20 km/h, bicycles and motorcycles turn purely via countersteering:\n\n" .
                    "• **The Golden Rule:**\n" .
                    "  - **Push Right Handlebar Forward → Lean Right → Bike Turns Right**\n" .
                    "  - **Push Left Handlebar Forward → Lean Left → Bike Turns Left**\n" .
                    "• **Why it Works:** Pushing the handlebar outward temporarily moves the contact patch out from under the bike, allowing gravity to lean the motorcycle into the corner instantly.\n" .
                    "• **In Mountain Ghats (Ooty, Kolli Hills):**\n" .
                    "  - Countersteering allows instant obstacle swerving without upsetting bike balance.\n" .
                    "  - Keep a relaxed grip on the handlebars; initiate lean with firm, smooth pressure.",
                'actions' => [
                    ['actionId' => 'PLAN_OOTY', 'label' => 'Plan Ghat Ride', 'icon' => '⛰️', 'actionType' => 'PLANNER']
                ]
            ];
        }

        if (preg_match('/\b(braking|brakes?|stopping|abs|front\s+brake|rear\s+brake|panic\s+braking|trail\s+braking)\b/i', $q)) {
            return [
                'text' => "🛑 **Motorcycle Braking Mastery & ABS Physics**\n\n" .
                    "• **70/30 Stopping Rule:**\n" .
                    "  - The **front brake provides 70% to 80%** of total stopping power due to forward weight transfer under deceleration.\n" .
                    "  - The rear brake stabilizes the chassis and prevents rear wheel lift.\n" .
                    "• **Progressive Braking Technique:**\n" .
                    "  - Squeeze front brake lever smoothly (10% pressure to compress fork springs) → then progressively squeeze up to 90% stopping power.\n" .
                    "  - Never grab or snatch the front brake lever abruptly, which washes out the front tire.\n" .
                    "• **Dual-Channel ABS:**\n" .
                    "  - Wheel speed sensors pulse brake hydraulic pressure 15–20 times per second to prevent lockup on wet tarmac, sand, or gravel.\n" .
                    "• **Trail Braking:** Lightly trailing front brake pressure until you spot the corner exit compresses front suspension, sharpening turn-in steering.",
                'actions' => [
                    ['actionId' => 'CHECKLIST', 'label' => 'Inspect Brakes', 'icon' => '🛠️', 'actionType' => 'CHECKLIST']
                ]
            ];
        }

        if (preg_match('/\b(engine\s+braking|ghats?\s+braking|downshifting|rev\s+matching)\b/i', $q)) {
            return [
                'text' => "⚙️ **Engine Braking on Steep Mountain descents**\n\n" .
                    "• **The Threat of Brake Fade:** On steep downhill ghats (e.g. Ooty Kalhatty 36 hairpins, Kolli Hills, Valparai), relying solely on disk brakes causes brake pads to overheat (>400°C), boiling brake fluid and causing **complete loss of braking**.\n" .
                    "• **Engine Braking Protocol:**\n" .
                    "  - Shift down to **2nd or 3rd gear** before descending.\n" .
                    "  - High engine compression naturally limits downhill velocity without heating brake discs.\n" .
                    "  - Use physical brakes only in brief, firm bursts before entering hairpin apexes, then release.\n" .
                    "• **Rev Matching (Blip Throttle):** A quick throttle blip before releasing the clutch during downshifts prevents rear wheel hop on aggressive decels.",
                'actions' => [
                    ['actionId' => 'PLAN_OOTY', 'label' => 'Plan Mountain Ride', 'icon' => '⛰️', 'actionType' => 'PLANNER']
                ]
            ];
        }

        if (preg_match('/\b(rain|monsoon|wet\s+roads?|slippery|riding\s+in\s+rain)\b/i', $q)) {
            return [
                'text' => "🌧️ **Wet Weather & Monsoon Motorcycle Riding Protocol**\n\n" .
                    "• **Tire Grip Reduction:** Wet tarmac reduces tire traction by **30% to 40%**. Increase following distance to at least **4 seconds**.\n" .
                    "• **First 15 Minutes Danger:** The first 15 minutes of light rain are the most dangerous: surface oil, rubber dust, and diesel mix into a greasy emulsion.\n" .
                    "• **Road Hazards to Avoid:**\n" .
                    "  - Painted zebra stripes and lane dividers (slick like ice when wet).\n" .
                    "  - Metal manhole covers and bridge expansion joints.\n" .
                    "  - Rainbow puddles (diesel spills at intersections).\n" .
                    "• **Vision & Visibility:**\n" .
                    "  - Install a **Pinlock anti-fog lens** inside your visor.\n" .
                    "  - Wear neon high-vis rain gear; keep headlight low-beam and tail light clean.\n" .
                    "• **Inputs:** Smooth on throttle, gradual on brakes, upright body posture.",
                'actions' => [
                    ['actionId' => 'CHECKLIST', 'label' => 'Rain Riding Checklist', 'icon' => '🌦️', 'actionType' => 'CHECKLIST']
                ]
            ];
        }

        if (preg_match('/\b(night\s+riding|riding\s+at\s+night|headlights?|auxiliary\s+lights?|fog\s+lights?)\b/i', $q)) {
            return [
                'text' => "🌙 **Night Motorcycle Riding Safety Guide**\n\n" .
                    "• **The Daylight Rule:** In motorcycle touring, rule #1 is **arrive at your night stay by 5:30 PM**. Night riding multiplies hazards fivefold.\n" .
                    "• **Highway Dangers at Night:**\n" .
                    "  - Unmarked speed breakers, stationary broken-down trucks without reflectors, cattle, and blinding high-beams from oncoming traffic.\n" .
                    "• **If You Must Ride at Night:**\n" .
                    "  - **Speed:** Reduce cruising speed by 25–30 km/h so your braking distance does not outrun your headlight throw.\n" .
                    "  - **Truck Pacing Strategy:** Follow a well-driven multi-axle truck at 50m distance — the truck clears stray cattle and potholes for you.\n" .
                    "  - **Clear Visor:** Never use tinted or mirror visors at night. Carry a clean, scratch-free clear visor.\n" .
                    "  - **Auxiliary Amber Fog Lights:** Amber/yellow light cuts through haze without reflecting back into your eyes.",
                'actions' => [
                    ['actionId' => 'CHECKLIST', 'label' => 'Pre-Ride Checklist', 'icon' => '📋', 'actionType' => 'CHECKLIST']
                ]
            ];
        }

        if (preg_match('/\b(group\s+riding|hand\s+signals?|staggered\s+formation|lead\s+rider|sweep\s+rider)\b/i', $q)) {
            return [
                'text' => "👥 **Group Motorcycle Riding & Formation Protocol**\n\n" .
                    "• **Highway Formation:** Ride in **staggered formation**:\n" .
                    "  - Lead rider rides on the left third of the lane.\n" .
                    "  - Second rider stays 2 seconds behind on the right third of the lane.\n" .
                    "  - Gives every rider a full unobstructed view and an emergency escape lane.\n" .
                    "• **Single File Rule:** Switch to single file on curves, ghat hairpins, narrow roads, and bad pavement.\n" .
                    "• **Key Roles:**\n" .
                    "  - **Road Captain (Lead):** Sets safe pace, navigates, and signals hazards.\n" .
                    "  - **Tail Sweep:** Experienced rider at the rear carrying tools, medical kit, and ensuring no rider gets left behind.\n" .
                    "• **Universal Hand Signals:**\n" .
                    "  - Left foot out: Hazard on left road surface (pothole/debris).\n" .
                    "  - Right foot out: Hazard on right road surface.\n" .
                    "  - Single finger up: Single file formation.\n" .
                    "  - Arm extended downward palm facing rear: Decelerate / Stop.",
                'actions' => [
                    ['actionId' => 'FIND_RIDERS', 'label' => 'Find Riding Partners', 'icon' => '👥', 'actionType' => 'FIND_RIDERS']
                ]
            ];
        }

        // 3. Mechanical Troubleshooting & Maintenance
        if (
            preg_match('/\b(chain|chains)\b/i', $q) && preg_match('/\b(clean|lube|lubricat\w*|slack|tighten|tension|spray|maintain|maintenance|grunge|sprocket|o-ring|x-ring)\b/i', $q) ||
            preg_match('/\bchain\s+(?:lube|lubrication|cleaning|slack|tension)\b/i', $q)
        ) {
            return [
                'text' => "⛓️ **Motorcycle Drive Chain Maintenance Guide**\n\n" .
                    "• **Cleaning & Lubing Frequency:** Clean and lube every **500 km** (or immediately after riding through rain, mud, or slush).\n" .
                    "• **Cleaning Agent & Method:**\n" .
                    "  - Use dedicated O-ring/X-ring safe chain cleaner or kerosene with a 3-sided grunge brush.\n" .
                    "  - *Never use petrol or diesel*, as they degrade and swell internal rubber O-rings/X-rings, trapping abrasive grit inside the rollers.\n" .
                    "  - Thoroughly wipe off all dirt and grime with a clean rag before spraying lubricant.\n" .
                    "• **Proper Lubing Technique:**\n" .
                    "  - Spray chain lube on the **inside** of the lower chain run right after a ride when the chain is warm (heat pulls lubricant into the rollers).\n" .
                    "  - Wait at least **20–30 minutes** before riding so the carrier solvent evaporates, preventing high-speed fling onto wheels and swingarm.\n" .
                    "• **Chain Slack Adjustment:**\n" .
                    "  - Measure freeplay midway between front and rear sprockets with the motorcycle on its side stand.\n" .
                    "  - Standard freeplay is **25 mm to 30 mm** (refer to your swingarm sticker for exact spec).",
                'actions' => [
                    ['actionId' => 'CHECKLIST', 'label' => 'Pre-Ride Checklist', 'icon' => '🛠️', 'actionType' => 'CHECKLIST']
                ]
            ];
        }

        if (preg_match('/\b(tire\s+pressure|tyre\s+pressure|psi|cold\s+tire|tire\s+inflation|air\s+pressure)\b/i', $q)) {
            return [
                'text' => "🛞 **Motorcycle Tire Pressure & Highway Touring Guide**\n\n" .
                    "• **Standard Highway PSI (Cold Reading):**\n" .
                    "  - Front Tire: **28 – 32 PSI**\n" .
                    "  - Rear Tire: **32 – 36 PSI** (Solo touring)\n" .
                    "• **With Pillion or Heavy Luggage:**\n" .
                    "  - Add **+2 to +3 PSI** to the rear tire (38–40 PSI) to prevent tire carcass overheating and sidewall wallowing.\n" .
                    "• **Ghat Roads & Loose Gravel:**\n" .
                    "  - Lower pressure by 2–3 PSI to widen contact patch and increase mechanical grip.\n" .
                    "• **Why Cold Checking Matters:** As tires roll at 90 km/h, friction heats internal air, raising pressure by 3–5 PSI. Always check with a digital gauge in the morning before riding.",
                'actions' => [
                    ['actionId' => 'CHECKLIST', 'label' => 'Pre-Ride Checklist', 'icon' => '📋', 'actionType' => 'CHECKLIST']
                ]
            ];
        }

        if (preg_match('/\b(engine\s+oil|oil\s+change|synthetic\s+oil|oil\s+grade|coolant|radiator)\b/i', $q)) {
            return [
                'text' => "🛢️ **Motorcycle Engine Oil & Thermal Care Guide**\n\n" .
                    "• **Oil Grade Selection:** 10W-40, 10W-50, or 15W-50 fully synthetic with **JASO MA2** rating (ensures motorcycle wet clutch won't slip).\n" .
                    "• **Replacement Interval:** Every **5,000 – 7,000 km** for fully synthetic oil (or 6 months). Always replace the oil filter alongside.\n" .
                    "• **Inspection Procedure:** Keep bike vertical on level ground for 5 minutes after a brief engine warm-up. Oil level should sit comfortably between the MIN and MAX markers on the sight glass.\n" .
                    "• **Liquid-Cooled Engines:** Check coolant expansion reservoir level; top up with 50/50 ethylene glycol distilled water mix.",
                'actions' => [
                    ['actionId' => 'CHECKLIST', 'label' => 'Maintenance Checklist', 'icon' => '🛠️', 'actionType' => 'CHECKLIST']
                ]
            ];
        }

        if (preg_match('/\b(battery|dead\s+battery|jump\s+start|fuse|fuses|electrical|aux\s+lights?\s+wiring)\b/i', $q)) {
            return [
                'text' => "⚡ **Motorcycle Electrical & Battery Health Guide**\n\n" .
                    "• **Terminal Voltage:** Fully charged 12V battery sits at **12.6V – 12.8V** with engine off, and **13.8V – 14.4V** when charging at 3,000 RPM.\n" .
                    "• **Dead Battery Highway Protocol:**\n" .
                    "  - Most modern fuel-injected bikes cannot bump start if the battery is below 9V (ECU and fuel pump require active voltage).\n" .
                    "  - Carry a compact 12V lithium jumper pack or jumper cables.\n" .
                    "• **Auxiliary Fog Lights Wiring:** Never splice directly into the headlight harness. Always wire auxiliary lights through a **4-pin 30A automotive relay and inline fuse** triggered by ignition switched 12V.",
                'actions' => [
                    ['actionId' => 'CHECKLIST', 'label' => 'Pre-Ride Checklist', 'icon' => '🛠️', 'actionType' => 'CHECKLIST']
                ]
            ];
        }

        if (preg_match('/\b(puncture|tubeless|flat\s+tire|patch|puncture\s+kit|tyre\s+puncture)\b/i', $q)) {
            return [
                'text' => "🔧 **Highway Tubeless Puncture Repair Guide**\n\n" .
                    "• **Essential Carry Kit:** Reamer tool, insertion needle, sticky rubber repair strips (worms), rubber solution, and a compact 12V / rechargeable tire inflator.\n" .
                    "• **Step-by-Step Highway Repair (No Wheel Removal Needed):**\n" .
                    "  1. Locate the nail/screw and mark with chalk.\n" .
                    "  2. Pull out the nail with pliers.\n" .
                    "  3. Insert reamer into the hole at the puncture angle to clean and rough the puncture channel.\n" .
                    "  4. Thread a rubber strip through the insertion needle eyelet and apply rubber glue.\n" .
                    "  5. Push the needle 2/3 into the tire hole, then pull the needle straight out without twisting.\n" .
                    "  6. Trim excess strip flush with tread (leave ~3mm).\n" .
                    "  7. Inflate to 32–36 PSI and test with soapy water for air bubbles.",
                'actions' => [
                    ['actionId' => 'CHECKLIST', 'label' => 'Repair Kit Checklist', 'icon' => '🛠️', 'actionType' => 'CHECKLIST']
                ]
            ];
        }

        if (preg_match('/\b(wobbl\w*|tank\s*slapper|handlebar\s+vibrat\w*|headshake|speed\s+wobbl\w*)\b/i', $q)) {
            return [
                'text' => "⚠️ **Motorcycle High-Speed Wobble & Headshake Recovery**\n\n" .
                    "• **What Causes a Speed Wobble:**\n" .
                    "  - Uneven or low front tire pressure (<24 PSI).\n" .
                    "  - Worn front tire with cupped tread profile.\n" .
                    "  - Loose or pitted steering head cone bearings.\n" .
                    "  - Unevenly loaded rear saddlebags / overloaded top box (lightens front wheel contact patch).\n" .
                    "• **Emergency Survival Technique If Wobble Starts:**\n" .
                    "  - **DO NOT GRIP HANDLEBARS TIGHTLY:** Gripping tightly acts as an amplifier, making the wobble violent.\n" .
                    "  - **Keep arms relaxed and loose at elbows.**\n" .
                    "  - **Grip fuel tank firmly with thighs and knees.**\n" .
                    "  - **Roll OFF the throttle gradually:** Do NOT slam on front brake (which compresses fork and worsens oscillation).\n" .
                    "  - Gently tap rear brake to stabilize the chassis until the wobble subsides naturally.",
                'actions' => [
                    ['actionId' => 'CHECKLIST', 'label' => 'Pre-Ride Checklist', 'icon' => '📋', 'actionType' => 'CHECKLIST']
                ]
            ];
        }

        // 4. Luggage & Packing
        if (preg_match('/\b(luggage|pack|packing|saddlebags?|tail\s+bag|tank\s+bag|bungee|rok\s+straps?)\b/i', $q)) {
            return [
                'text' => "🎒 **Motorcycle Touring Packing & Luggage Setup**\n\n" .
                    "• **Luggage Layout Strategy:**\n" .
                    "  - **Tank Bag:** Essentials needed on the go — phone, wallet, power bank, documents, sunglasses, tire pressure gauge, visor cleaner.\n" .
                    "  - **Tail Bag / Dry Duffel (40L–50L):** Waterproof duffel mounted longitudinally or across pillion seat.\n" .
                    "  - **Saddlebags:** Clothes, spares, heavier gear.\n" .
                    "• **Weight Distribution Rule:**\n" .
                    "  - Heavy items (tools, spares, fluids) go **low and forward** (near center of gravity).\n" .
                    "  - Never overload a rear tail rack hanging far behind the rear axle, which makes the front wheel dangerously light and causes speed wobbles.\n" .
                    "• **Securing Your Luggage:**\n" .
                    "  - Use **ROK Straps** (nylon webbing + rubber tensioner) instead of elastic bungee cords. Bungees stretch under highway wind and hooks can snap into eyes or spokes.\n" .
                    "  - Line interior bags with heavy-duty garbage bags for 100% waterproof protection.",
                'actions' => [
                    ['actionId' => 'CHECKLIST', 'label' => 'Packing Checklist', 'icon' => '📋', 'actionType' => 'CHECKLIST']
                ]
            ];
        }

        // 5. Rider Health & Physical Endurance
        if (preg_match('/\b(fatigue|tired|back\s+pain|saddle\s+sore|seat\s+pain|wrist\s+pain|hydration|water)\b/i', $q)) {
            return [
                'text' => "💪 **Touring Rider Endurance & Physical Ergonomics**\n\n" .
                    "• **Combating Saddle Soreness:**\n" .
                    "  - Take a 10-minute break every **100 km or 90 minutes**.\n" .
                    "  - Wear seamless athletic cycling compression shorts under riding pants to eliminate friction chafing.\n" .
                    "  - Consider air cushions (Ride On Air) or gel seats for 500+ km daily stints.\n" .
                    "• **Preventing Wrist & Shoulder Pain:**\n" .
                    "  - **Core Support:** Squeeze the tank with knees and engage your core abdominal muscles. Your hands should rest feather-light on the handlebars with zero upper-body weight.\n" .
                    "• **Hydration & Electrolytes:**\n" .
                    "  - Carry a **2L to 3L hydration pack** with drinking straw inside helmet.\n" .
                    "  - Wind dehydration causes slow reaction times, headaches, and micro-sleeps. Mix ORS electrolytes into your morning water bottle.",
                'actions' => [
                    ['actionId' => 'PLAN_TRIP', 'label' => 'Plan Itinerary', 'icon' => '🏍️', 'actionType' => 'PLANNER']
                ]
            ];
        }

        if (preg_match('/\b(ams|altitude|mountain\s+sickness|diamox|leh\s+acclimatization|high\s+altitude)\b/i', $q)) {
            return [
                'text' => "🏔️ **High Altitude Acclimatization & AMS Guide (Ladakh & Spiti)**\n\n" .
                    "• **What is AMS (Acute Mountain Sickness):** Occurs above 2,500m (8,200 ft) due to reduced atmospheric pressure and oxygen thinning.\n" .
                    "• **Crucial Acclimatization Protocol:**\n" .
                    "  - **Mandatory 48-Hour Rest in Leh (3,500m):** Do not cross high passes (Khardung La, Chang La) on day 1 or 2. Rest, walk lightly, and let your body produce red blood cells.\n" .
                    "• **Symptoms to Watch:** Throbbing headache, nausea, dizziness, insomnia, breathlessness.\n" .
                    "• **Medical Preventatives:**\n" .
                    "  - Consult a doctor regarding **Diamox (Acetazolamide 250mg)** taken twice daily starting 24h before ascent.\n" .
                    "  - Carry portable oxygen cans (Oxy99) in your tank bag.\n" .
                    "  - Drink 4–5 liters of water daily. Avoid alcohol and smoking completely.\n" .
                    "• **Golden Mountain Rule:** If symptoms worsen to confusion or breathlessness at rest, **descend immediately**.",
                'actions' => [
                    ['actionId' => 'CHECKLIST', 'label' => 'Ladakh Prep Checklist', 'icon' => '🏔️', 'actionType' => 'CHECKLIST']
                ]
            ];
        }

        // 6. Legal, Documents & Police Checks in India
        if (preg_match('/\b(police|checking|fines?|traffic\s+police|challan|digilocker|mparivahan|documents?\s+check)\b/i', $q)) {
            return [
                'text' => "👮 **Motorcycle Highway Documents & Police Checks in India**\n\n" .
                    "• **Mandatory Documents Required by Law:**\n" .
                    "  1. **Original Driving License** with motorcycle gear endorsement.\n" .
                    "  2. **Vehicle Registration Certificate (RC)**.\n" .
                    "  3. **Comprehensive Insurance Policy**.\n" .
                    "  4. **Pollution Under Control (PUC) Certificate** (valid for 6-12 months).\n" .
                    "• **DigiLocker / mParivahan Legal Validity:**\n" .
                    "  - Under **Rule 139 of the Central Motor Vehicles Rules (CMVR)** and Ministry of Road Transport advisory, electronic documents stored in the official **DigiLocker or mParivahan app are 100% legally valid across all Indian states**. Police cannot demand physical papers or confiscate digital documents.\n" .
                    "• **Helmet Law:** ECE/ISI certified helmet is mandatory for rider AND pillion under Section 129 of MV Act.\n" .
                    "• **Action Cameras / GoPros:** Strictly legal for riding safety recording on public highways unless specifically entering restricted military zones.",
                'actions' => [
                    ['actionId' => 'CHECKLIST', 'label' => 'Documents Checklist', 'icon' => '📄', 'actionType' => 'CHECKLIST']
                ]
            ];
        }

        // 7. RouteMate App Functionality & Features
        if (preg_match('/\b(how\s+to\s+create\s+(?:a\s+)?team|create\s+team|create\s+trip)\b/i', $q)) {
            return [
                'text' => "🏍️ **How to Create a Riding Team in RouteMate**\n\n" .
                    "1. Open the **Home** screen or tap the **Teams** tab.\n" .
                    "2. Tap the blue **Create Trip / Create Team** button.\n" .
                    "3. Enter Team Name, Destination, Starting City, Riding Dates, Budget, and Experience Level.\n" .
                    "4. Tap **Start from My Current Location** to automatically pull your real-time GPS coordinates!\n" .
                    "5. Hit **Create Riding Team** — your trip is instantly saved to the database, and matching riders travelling this corridor can discover and send join requests!",
                'actions' => [
                    ['actionId' => 'FIND_RIDERS', 'label' => 'Explore Active Riders', 'icon' => '👥', 'actionType' => 'FIND_RIDERS']
                ]
            ];
        }

        if (preg_match('/\b(emergency|sos|safety\s+alert|how\s+does\s+sos\s+work)\b/i', $q)) {
            return [
                'text' => "🚨 **How RouteMate Emergency SOS Works**\n\n" .
                    "• **One-Tap Emergency Alert:** Tapping the red SOS button activates high-priority emergency protocol.\n" .
                    "• **Instant GPS Broadcasting:** Sends an emergency SMS & alert notification containing your exact GPS latitude, longitude, and map link to your pre-configured emergency contacts.\n" .
                    "• **Nearby Riders Broadcast:** In an active group ride, an alert sounds on all connected team members' phones with a direct navigation route to your exact coordinates.\n" .
                    "• **Configure Contacts:** Go to **Profile → Emergency SOS Contacts** to add trusted family & friends.",
                'actions' => [
                    ['actionId' => 'EMERGENCY_SOS', 'label' => 'Configure SOS Contacts', 'icon' => '🚨', 'actionType' => 'SOS']
                ]
            ];
        }

        // 8. General Conversational / Assistant Fallback
        if (preg_match('/\b(who\s+are\s+you|what\s+is\s+routemate|what\s+can\s+you\s+do|help|features?)\b/i', $q)) {
            return [
                'text' => "🏍️ **Welcome to RouteMate AI Travel Assistant!**\n\n" .
                    "I am your dedicated motorcycle touring copilot, engineered for Indian highway navigation, ghat safety, and community touring.\n\n" .
                    "**Here is what I can do for you:**\n" .
                    "• 🗺️ **Itinerary Planning:** Generate custom multi-day motorcycle itineraries between any Indian cities with road distances and daily segment schedules.\n" .
                    "• 📍 **Corridor Discovery:** Find verified scenic viewpoints, dhabas, fuel stations, and attractions directly along your highway route.\n" .
                    "• ⛽ **Fuel Math:** Calculate exact litres and costs based on your motorcycle's mileage and distance.\n" .
                    "• 👥 **Rider Connect:** Discover compatible registered riders with shared destinations and verified match scores.\n" .
                    "• 🌤️ **Live Weather:** Check Open-Meteo mountain and highway weather forecasts.\n" .
                    "• 🛠️ **Maintenance & Safety:** Instant advice on tire pressure, chain lube, braking, and luggage setup.\n\n" .
                    "What route or motorcycle question would you like help with today?",
                'actions' => [
                    ['actionId' => 'PLAN_OOTY', 'label' => 'Plan Chennai to Ooty', 'icon' => '🏍️', 'actionType' => 'PLANNER'],
                    ['actionId' => 'SEASONAL', 'label' => 'Best Places This Season', 'icon' => '🌤️', 'actionType' => 'SEASONAL']
                ]
            ];
        }

        // General smart motorcycle domain synthesis for any open question
        return [
            'text' => "🏍️ **RouteMate Touring Assistant Advice**\n\n" .
                "Regarding your inquiry: *\"" . htmlspecialchars($query) . "\"*\n\n" .
                "• **Touring Perspective:** In Indian motorcycle travel, preparation, proper gear (ECE helmet, Level 2 armor), and daylight timing make every journey rewarding and safe.\n" .
                "• **Routes & Planning:** I can calculate exact road distances via OpenStreetMap and plan complete multi-day itineraries between any Indian towns or from your current GPS location.\n" .
                "• **Maintenance & Fuel:** Check fuel requirements anytime by asking *'How much fuel for [X] km?'*, or ask for chain, tire pressure, and mechanical inspection guides.\n" .
                "• **Community Connect:** You can discover real riding partners heading in your direction from the **Riders** tab.\n\n" .
                "Tell me your destination or origin, and I'll generate a complete route plan for you!",
            'actions' => [
                ['actionId' => 'SEASONAL', 'label' => 'Best Places This Season', 'icon' => '🌤️', 'actionType' => 'SEASONAL'],
                ['actionId' => 'FIND_RIDERS', 'label' => 'Find Riders', 'icon' => '👥', 'actionType' => 'FIND_RIDERS']
            ]
        ];
    }
}
