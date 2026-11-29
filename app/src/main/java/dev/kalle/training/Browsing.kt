package dev.kalle.training
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
@Composable fun savedScroll(key:String):ScrollState{val prefs=LocalContext.current.getSharedPreferences("scroll",0);val state=remember(key){ScrollState(prefs.getInt(key,0))};LaunchedEffect(state){snapshotFlow{state.value}.collect{prefs.edit().putInt(key,it).apply()}};return state}
@Composable fun savedList(key:String):LazyListState{val prefs=LocalContext.current.getSharedPreferences("scroll",0);val state=remember(key){LazyListState(prefs.getInt("$key-index",0),prefs.getInt("$key-offset",0))};LaunchedEffect(state){snapshotFlow{state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset}.collect{prefs.edit().putInt("$key-index",it.first).putInt("$key-offset",it.second).apply()}};return state}
