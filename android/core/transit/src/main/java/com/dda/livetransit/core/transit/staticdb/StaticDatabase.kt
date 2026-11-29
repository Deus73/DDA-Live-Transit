package com.dda.livetransit.core.transit.staticdb

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities=[RouteEntity::class, StopEntity::class, TripEntity::class, ShapePointEntity::class, StopTimeEntity::class], version=1, exportSchema=false)
abstract class StaticDatabase: RoomDatabase() { abstract fun dao(): StaticDao }
