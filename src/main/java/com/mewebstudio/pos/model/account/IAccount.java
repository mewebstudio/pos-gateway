package com.mewebstudio.pos.model.account;

import com.mewebstudio.pos.Enums;

/**
 * IAccount.
 *
 * <p>Marker interface for all gateway account credential types.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 */
public interface IAccount {
    /**
     * Returns the preferred language for gateway API requests and UI responses.
     *
     * @return language setting
     */
    Enums.Language getLanguage();
}
