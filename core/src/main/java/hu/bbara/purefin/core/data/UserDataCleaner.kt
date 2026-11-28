package hu.bbara.purefin.core.data

/**
 * Clears the cached data that belongs to the signed-in user (home cache, in-memory catalog,
 * search state). Device preferences and downloads are not touched.
 */
interface UserDataCleaner {
    suspend fun clearUserData()
}
