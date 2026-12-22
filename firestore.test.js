const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const PASSENGER_UID = "passenger_001";
const DRIVER_UID = "driver_002";
const INTRUDER_UID = "intruder_003";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validRidePayload(passengerId = PASSENGER_UID, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    passengerId,
    passengerName: "أحمد",
    pickupName: "ميدان التحرير، القاهرة",
    pickupLat: 30.0444,
    pickupLng: 31.2357,
    dropoffName: "مدينة نصر، سيتي ستارز",
    dropoffLat: 30.0729,
    dropoffLng: 31.3452,
    vehicleTier: "ECONOMY",
    paymentMethod: "CASH",
    offeredFare: 85,
    agreedFare: 0,
    distanceKm: 11.4,
    estimatedMinutes: 24,
    status: "NEGOTIATING",
    previewMode: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validOfferPayload(rideId, passengerId, driverId, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    rideId,
    passengerId,
    driverId,
    driverName: "كريم محمود",
    driverVehicle: "هيونداي إلنترا أبيض",
    driverPlate: "ق ب ج 4821",
    driverRating: 4.9,
    driverTrips: 1420,
    offeredPrice: 95,
    etaMinutes: 4,
    distanceToPickupKm: 1.2,
    driverLat: 30.049,
    driverLng: 31.241,
    status: "PENDING",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write profiles, saved places, or rides", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(PASSENGER_UID).get());
  await assertFails(unauth.collection("rides").get());
  await assertFails(
    unauth.collection("rides").doc("ride_1").set(validRidePayload())
  );
});

test("User profile is strictly owner-only and rejects cross-user access and extra fields", async () => {
  const ownerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const intruderDb = testEnv.authenticatedContext(INTRUDER_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    ownerDb.collection("users").doc(PASSENGER_UID).set({
      userId: PASSENGER_UID,
      displayName: "أحمد محمود",
      preferredMode: "PASSENGER",
      rating: 4.9,
      totalTrips: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(intruderDb.collection("users").doc(PASSENGER_UID).get());
  await assertFails(
    ownerDb.collection("users").doc(PASSENGER_UID).update({
      rating: 5.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    ownerDb.collection("users").doc(PASSENGER_UID).update({
      preferredMode: "DRIVER",
      vehicleModel: "تويوتا كورولا",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Shadow field injection rejected
  await assertFails(
    ownerDb.collection("users").doc(PASSENGER_UID).set({
      id: PASSENGER_UID,
      userId: PASSENGER_UID,
      displayName: "أحمد",
      preferredMode: "PASSENGER",
      rating: 4.9,
      totalTrips: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Saved places subcollection is owner-isolated and supports empty list", async () => {
  const ownerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(INTRUDER_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    ownerDb.collection("users").doc(PASSENGER_UID).collection("saved_places").get()
  );
  await assertFails(
    otherDb.collection("users").doc(PASSENGER_UID).collection("saved_places").get()
  );

  await assertSucceeds(
    ownerDb
      .collection("users")
      .doc(PASSENGER_UID)
      .collection("saved_places")
      .doc("home_1")
      .set({
        label: "المنزل",
        address: "المعادي، شارع 9",
        lat: 29.9602,
        lng: 31.2569,
        category: "HOME",
        createdAt: now,
        updatedAt: now,
      })
  );
  await assertFails(
    otherDb
      .collection("users")
      .doc(PASSENGER_UID)
      .collection("saved_places")
      .doc("home_1")
      .get()
  );
});

test("Ride creation, driver offer, acceptance, live tracking telemetry, completion, and rating", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const intruderDb = testEnv.authenticatedContext(INTRUDER_UID).firestore();

  // Passenger creates ride
  await assertSucceeds(
    passengerDb.collection("rides").doc("ride_1").set(validRidePayload())
  );

  // Future timestamp rejected
  await assertFails(
    passengerDb
      .collection("rides")
      .doc("ride_future")
      .set(validRidePayload(PASSENGER_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Queries align with security rules
  await assertSucceeds(
    passengerDb.collection("rides").where("passengerId", "==", PASSENGER_UID).get()
  );
  await assertSucceeds(
    driverDb.collection("rides").where("status", "==", "NEGOTIATING").get()
  );
  await assertFails(intruderDb.collection("rides").get());

  // Driver submits counter-offer
  await assertSucceeds(
    driverDb
      .collection("rides")
      .doc("ride_1")
      .collection("offers")
      .doc("offer_1")
      .set(validOfferPayload("ride_1", PASSENGER_UID, DRIVER_UID))
  );

  // Passenger cannot spoof offer from self
  await assertFails(
    passengerDb
      .collection("rides")
      .doc("ride_1")
      .collection("offers")
      .doc("offer_self")
      .set(validOfferPayload("ride_1", PASSENGER_UID, PASSENGER_UID))
  );

  // Intruder cannot list offers
  await assertFails(
    intruderDb.collection("rides").doc("ride_1").collection("offers").get()
  );
  await assertSucceeds(
    passengerDb
      .collection("rides")
      .doc("ride_1")
      .collection("offers")
      .where("passengerId", "==", PASSENGER_UID)
      .get()
  );

  // Passenger accepts driver offer
  await assertSucceeds(
    passengerDb.collection("rides").doc("ride_1").update({
      status: "EN_ROUTE_PICKUP",
      agreedFare: 95,
      previewMode: false,
      driverId: DRIVER_UID,
      driverName: "كريم محمود",
      driverVehicle: "هيونداي إلنترا أبيض",
      driverPlate: "ق ب ج 4821",
      driverRating: 4.9,
      driverLat: 30.049,
      driverLng: 31.241,
      driverBearing: 180,
      driverSpeedKmh: 36,
      remainingDistanceKm: 1.2,
      remainingEtaMin: 4,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Intruder cannot update driver location telemetry
  await assertFails(
    intruderDb.collection("rides").doc("ride_1").update({
      driverLat: 30.05,
      driverLng: 31.25,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Non-preview mode blocks passenger from spoofing driver telemetry
  await assertFails(
    passengerDb.collection("rides").doc("ride_1").update({
      driverLat: 30.045,
      driverLng: 31.236,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Assigned driver updates live GPS position and transitions to IN_TRIP -> COMPLETED
  await assertSucceeds(
    driverDb.collection("rides").doc("ride_1").update({
      status: "IN_TRIP",
      driverLat: 30.052,
      driverLng: 31.265,
      driverBearing: 72,
      driverSpeedKmh: 48,
      remainingDistanceKm: 8.5,
      remainingEtaMin: 16,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  await assertSucceeds(
    driverDb.collection("rides").doc("ride_1").update({
      status: "COMPLETED",
      driverLat: 30.0729,
      driverLng: 31.3452,
      remainingDistanceKm: 0,
      remainingEtaMin: 0,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Terminal state lock: driver cannot reopen completed ride
  await assertFails(
    driverDb.collection("rides").doc("ride_1").update({
      status: "IN_TRIP",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Passenger rates completed ride once
  await assertSucceeds(
    passengerDb.collection("rides").doc("ride_1").update({
      passengerRating: 5,
      passengerNote: "رحلة ممتازة وقيادة هادئة",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  // Cannot rate twice
  await assertFails(
    passengerDb.collection("rides").doc("ride_1").update({
      passengerRating: 1,
      updatedAt: new Date(Date.now() - 50),
    })
  );
});

test("Preview mode allows owning passenger to stream live route telemetry updates", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  await assertSucceeds(
    passengerDb
      .collection("rides")
      .doc("ride_prev")
      .set(validRidePayload(PASSENGER_UID, { previewMode: true }))
  );

  await assertSucceeds(
    passengerDb.collection("rides").doc("ride_prev").update({
      status: "EN_ROUTE_PICKUP",
      agreedFare: 85,
      previewMode: true,
      driverId: "preview_driver_1",
      driverName: "طارق حسن",
      driverVehicle: "نيسان صني فضي",
      driverPlate: "م ن ر 7192",
      driverRating: 4.8,
      driverLat: 30.048,
      driverLng: 31.239,
      driverBearing: 120,
      driverSpeedKmh: 34,
      remainingDistanceKm: 0.9,
      remainingEtaMin: 3,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    passengerDb.collection("rides").doc("ride_prev").update({
      driverLat: 30.046,
      driverLng: 31.237,
      remainingDistanceKm: 0.4,
      remainingEtaMin: 1,
      updatedAt: new Date(Date.now() - 300),
    })
  );
});
