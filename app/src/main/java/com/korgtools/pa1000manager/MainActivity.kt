    ) { padding ->
        when (selectedTab) {
            0 -> DashboardScreen(modifier = Modifier.padding(padding))
            1 -> StyleScreen(modifier = Modifier.padding(padding))
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(text = tabs[selectedTab], style = MaterialTheme.typography.headlineSmall)
                Text(text = "Siap digunakan.")
            }
        }
    }
