package com.example.debugtoggles;

interface IShellService {
    // Shizuku UserService の規約で予約されたトランザクションコード
    void destroy() = 16777114;

    String exec(String command) = 1;
}
